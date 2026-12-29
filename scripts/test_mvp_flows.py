#!/usr/bin/env python3
"""Real UDP flows against the business server through the fault-injection proxy (M3-I1).

Requires a PostgreSQL database loaded with migrations + seed (bash database/verify.sh),
psql in PATH, JDK 17+ and the server dependencies (same as server/scripts/test.py).

Scenarios:
  1. CREATE_BOOKING with the first response lost, identical retry with the same requestId
     -> one booking, GET_REQUEST_STATUS returns the stored result.
  2. CREATE_BOOKING duplicated on the wire -> one booking, one seat taken.
  3. CANCEL_BOOKING replayed / duplicated / sent again with a new requestId
     -> CANCELLED every time, exactly one seat returned.
  4. Two travelers on the last seat -> one success, one NO_CAPACITY.
  5. Contract coherence: response fields match docs/integration/contrat-mobile-backend.md
     and GET_DEPART remainingSeats equals the database value.

Test fixtures (two departures and their tariffs) are created before the run and removed
after it. No demo departure is modified.
"""
from __future__ import annotations

from datetime import datetime, timedelta
import hashlib
import json
import os
from pathlib import Path
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import time
from uuid import uuid4
from zoneinfo import ZoneInfo

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'scripts'))
from udp_fault_proxy import FaultProxy  # noqa: E402

ZONE = ZoneInfo('Africa/Douala')
AGENCY_MVAN = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'
TRAJET_YDE_DLA = '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'
DEP1 = 'a0000000-0000-4000-8000-000000000001'
DEP2 = 'a0000000-0000-4000-8000-000000000002'
TARIF1 = 'b0000000-0000-4000-8000-000000000001'
TARIF2 = 'b0000000-0000-4000-8000-000000000002'
CAPACITY1 = 10
DEMO_PASS = 'AllGoDemo#2026'
TRACKED_REQUESTS: list[str] = []


class CheckError(AssertionError):
    pass


def check(condition, message):
    if not condition:
        raise CheckError(message)


def db_settings():
    return {
        'DB_HOST': os.environ.get('DB_HOST', 'localhost'),
        'DB_PORT': os.environ.get('DB_PORT', '5432'),
        'DB_NAME': os.environ.get('DB_NAME', 'allgocm'),
        'DB_USER': os.environ.get('DB_USER', 'allgocm_app'),
        'DB_PASSWORD': os.environ.get('DB_PASSWORD', ''),
    }


def psql(sql: str) -> str:
    psql_bin = shutil.which('psql')
    if not psql_bin:
        raise RuntimeError('psql not found in PATH (install postgresql-client)')
    db = db_settings()
    env = os.environ.copy()
    env['PGPASSWORD'] = db['DB_PASSWORD']
    result = subprocess.run(
        [psql_bin, '-h', db['DB_HOST'], '-p', db['DB_PORT'], '-U', db['DB_USER'],
         '-d', db['DB_NAME'], '-v', 'ON_ERROR_STOP=1', '-t', '-A', '-c', sql],
        capture_output=True, text=True, env=env, timeout=30)
    if result.returncode != 0:
        raise RuntimeError('psql failed: ' + result.stderr.strip())
    return result.stdout.strip()


def query_int(sql: str) -> int:
    value = psql(sql)
    check(value.lstrip('-').isdigit(), 'unexpected SQL result: ' + value)
    return int(value)


def places(departure_id: str) -> int:
    return query_int(f"SELECT places_dispo FROM depart_programme WHERE id = '{departure_id}'")


def reservations_for_departure(departure_id: str) -> int:
    return query_int(f"SELECT COUNT(*) FROM reservation WHERE depart_id = '{departure_id}'")


def reservations_for_request(request_id: str) -> int:
    return query_int(f"SELECT COUNT(*) FROM reservation WHERE request_id = '{request_id}'")


def reservation_status(booking_id: str) -> str:
    return psql(f"SELECT statut FROM reservation WHERE id = '{booking_id}'")


def cleanup_fixtures():
    ids = ','.join("'" + rid + "'" for rid in TRACKED_REQUESTS) or "'00000000-0000-0000-0000-000000000000'"
    sql = (
        f"DELETE FROM billet WHERE reservation_id IN "
        f"(SELECT id FROM reservation WHERE depart_id IN ('{DEP1}','{DEP2}'));"
        f"DELETE FROM reservation WHERE depart_id IN ('{DEP1}','{DEP2}');"
        f"DELETE FROM request_results WHERE request_id IN ({ids});"
        f"DELETE FROM tarif WHERE depart_id IN ('{DEP1}','{DEP2}');"
        f"DELETE FROM depart_programme WHERE id IN ('{DEP1}','{DEP2}');"
    )
    psql(sql)


def prepare_fixtures():
    cleanup_fixtures()
    day = (datetime.now(ZONE) + timedelta(days=2)).date().isoformat()
    sql = (
        "INSERT INTO depart_programme (id, agence_id, trajet_id, type_service, date_depart, "
        "heure_depart, capacite_totale, places_dispo, statut) VALUES "
        f"('{DEP1}', '{AGENCY_MVAN}', '{TRAJET_YDE_DLA}', 'BUS', '{day}', '11:00:00', {CAPACITY1}, {CAPACITY1}, 'OPEN'),"
        f"('{DEP2}', '{AGENCY_MVAN}', '{TRAJET_YDE_DLA}', 'BUS', '{day}', '12:00:00', 1, 1, 'OPEN');"
        "INSERT INTO tarif (id, depart_id, categorie, prix_xaf) VALUES "
        f"('{TARIF1}', '{DEP1}', 'STANDARD', 5000),"
        f"('{TARIF2}', '{DEP2}', 'STANDARD', 6000);"
    )
    psql(sql)
    return day


def ensure_dependencies():
    server_dir = ROOT / 'server'
    lock = json.loads((server_dir / 'dependencies.lock.json').read_text(encoding='utf-8'))
    deps = server_dir / '.deps'
    deps.mkdir(exist_ok=True)
    jar = deps / f"postgresql-{lock['version']}.jar"
    if not jar.exists() or hashlib.sha256(jar.read_bytes()).hexdigest() != lock['sha256']:
        import urllib.request
        with urllib.request.urlopen(lock['repository'], timeout=60) as response:
            data = response.read(3 * 1024 * 1024 + 1)
        if len(data) > 3 * 1024 * 1024 or hashlib.sha256(data).hexdigest() != lock['sha256']:
            raise RuntimeError('PostgreSQL JDBC checksum or size mismatch')
        jar.write_bytes(data)
    jackson = ROOT / 'protocol/.deps/jackson-core-2.23.0.jar'
    dtls_jars = sorted((ROOT / 'dtls/.deps').glob('*.jar'))
    if not jackson.exists() or not dtls_jars:
        subprocess.run([sys.executable, str(ROOT / 'protocol/scripts/test.py')],
                       cwd=ROOT, check=True, timeout=300)
        dtls_jars = sorted((ROOT / 'dtls/.deps').glob('*.jar'))
    return os.pathsep.join(map(str, [jar, jackson, *dtls_jars]))


def compile_server(classpath: str):
    javac, java = shutil.which('javac'), shutil.which('java')
    if not javac or not java:
        raise RuntimeError('JDK 17+ with javac and java in PATH required')
    sources = []
    for directory in ['common/src/main/java', 'dtls/src/main/java',
                      'protocol/src/main/java', 'server/src/main/java']:
        sources.extend(sorted((ROOT / directory).rglob('*.java')))
    build = ROOT / 'server/build'
    build.mkdir(exist_ok=True)
    subprocess.run([javac, '--release', '17', '-encoding', 'UTF-8', '-cp', classpath,
                    '-d', str(build), *map(str, sources)], cwd=ROOT, check=True, timeout=120)
    return java, build


def free_udp_port() -> int:
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.bind(('127.0.0.1', 0))
    port = sock.getsockname()[1]
    sock.close()
    return port


def start_server(java: str, build: Path, classpath: str, port: int):
    env = os.environ.copy()
    env.update(db_settings())
    env.update(SERVER_BIND='127.0.0.1', SERVER_UDP_PORT=str(port), SERVER_MODE='UDP')
    log = tempfile.TemporaryFile()
    proc = subprocess.Popen(
        [java, '-cp', str(build) + os.pathsep + classpath, 'cm.allgo.server.Main'],
        cwd=ROOT, env=env, stdout=log, stderr=subprocess.STDOUT)
    address = ('127.0.0.1', port)
    deadline = time.monotonic() + 20
    last_error = None
    while time.monotonic() < deadline:
        if proc.poll() is not None:
            break
        try:
            with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
                _, response = request(sock, address, 'PING', {}, timeout=0.5)
                if response.get('ok') is True:
                    return proc, log
        except (OSError, ValueError, KeyError) as error:
            last_error = error
            time.sleep(0.25)
    log.seek(0)
    output = log.read().decode('utf-8', errors='replace')
    proc.kill()
    raise RuntimeError(f'server did not answer PING (last error: {last_error})\n{output[-2000:]}')


def new_socket(timeout=1.5) -> socket.socket:
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.bind(('127.0.0.1', 0))
    sock.settimeout(timeout)
    return sock


def encode_request(request_id: str, action: str, token, payload) -> bytes:
    return json.dumps({
        'v': 1, 'requestId': request_id, 'action': action,
        'sessionToken': token, 'payload': payload,
    }, ensure_ascii=False, separators=(',', ':')).encode('utf-8')


def request(sock: socket.socket, address, action: str, payload, token=None,
            request_id: str | None = None, timeout: float = 1.5):
    request_id = request_id or str(uuid4())
    message = encode_request(request_id, action, token, payload)
    sock.sendto(message, address)
    deadline = time.monotonic() + timeout
    while True:
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise TimeoutError(f'no response for {action} ({request_id})')
        sock.settimeout(remaining)
        data, _ = sock.recvfrom(4096)
        try:
            document = json.loads(data.decode('utf-8'))
        except (UnicodeDecodeError, json.JSONDecodeError):
            continue
        if document.get('requestId') == request_id:
            return request_id, document


def track(request_id: str) -> str:
    TRACKED_REQUESTS.append(request_id)
    return request_id


def login(address, email: str, password: str = DEMO_PASS) -> tuple[socket.socket, str]:
    sock = new_socket()
    _, response = request(sock, address, 'LOGIN', {'email': email, 'password': password})
    check(response.get('ok') is True, 'LOGIN failed: ' + json.dumps(response))
    token = response['data']['sessionToken']
    check(isinstance(token, str) and len(token) == 43, 'session token must be 43 chars')
    return sock, token


def expect_timeout(send, timeout=0.8):
    try:
        return send(timeout)
    except (TimeoutError, socket.timeout):
        return None


def scenario_loss(address, token1):
    proxy = FaultProxy(address, drop_first_response=True)
    proxy.start()
    try:
        sock = new_socket()
        rid = track(str(uuid4()))
        payload = {'departureId': DEP1, 'tarifId': TARIF1}
        message = encode_request(rid, 'CREATE_BOOKING', token1, payload)
        # First copy: the server answers but the proxy drops the response.
        sock.sendto(message, proxy.address())
        sock.settimeout(0.9)
        try:
            sock.recvfrom(4096)
            raise CheckError('first response should have been dropped')
        except socket.timeout:
            pass
        check(proxy.stats['responses_dropped'] == 1, 'proxy did not drop the first response')

        # Identical retry with the same requestId and the same bytes.
        sock.sendto(message, proxy.address())
        sock.settimeout(2.0)
        deadline = time.monotonic() + 2.0
        response = None
        while time.monotonic() < deadline:
            data, _ = sock.recvfrom(4096)
            document = json.loads(data.decode('utf-8'))
            if document.get('requestId') == rid:
                response = document
                break
        check(response is not None and response.get('ok') is True,
              'retry after lost response must succeed: ' + json.dumps(response))
        booking = response['data']['booking']
        check(booking['status'] == 'CONFIRMED', 'booking must be CONFIRMED, not PAID')
        check(booking['departureId'] == DEP1 and booking['tarifId'] == TARIF1, 'booking ids mismatch')
        check(booking['priceXaf'] == 5000, 'price must come from the tariff table')
        check(reservations_for_request(rid) == 1, 'exactly one reservation expected for the lost-response retry')
        check(places(DEP1) == CAPACITY1 - 1, 'exactly one seat must be taken')

        # Recovery screen: GET_REQUEST_STATUS returns the stored result.
        status_sock = new_socket()
        _, status = request(status_sock, address, 'GET_REQUEST_STATUS',
                            {'originalRequestId': rid}, token1)
        check(status.get('ok') is True and status['data']['state'] == 'COMPLETED',
              'GET_REQUEST_STATUS must be COMPLETED: ' + json.dumps(status))
        check(status['data']['booking']['id'] == booking['id'], 'status must return the same booking')

        # Contract coherence: GET_DEPART exposes the same remaining seats as the database.
        _, detail = request(status_sock, address, 'GET_DEPART', {'departureId': DEP1})
        check(detail.get('ok') is True, 'GET_DEPART failed')
        check(detail['data']['departure']['remainingSeats'] == places(DEP1),
              'GET_DEPART remainingSeats differs from database')
        status_sock.close()
        sock.close()
        return booking
    finally:
        proxy.stop()


def scenario_duplicate(address, token1):
    proxy = FaultProxy(address, duplicate_request=1)
    proxy.start()
    try:
        sock = new_socket()
        rid = track(str(uuid4()))
        payload = {'departureId': DEP1, 'tarifId': TARIF1}
        message = encode_request(rid, 'CREATE_BOOKING', token1, payload)
        sock.sendto(message, proxy.address())
        sock.settimeout(2.0)
        response = None
        deadline = time.monotonic() + 2.0
        while time.monotonic() < deadline:
            try:
                data, _ = sock.recvfrom(4096)
            except socket.timeout:
                break
            document = json.loads(data.decode('utf-8'))
            if document.get('requestId') == rid and document.get('ok') is True:
                response = document
                break
        time.sleep(0.3)
        check(proxy.stats['requests_duplicated'] == 1, 'proxy did not duplicate the request')
        check(response is not None, 'duplicated CREATE_BOOKING must get a response')
        booking = response['data']['booking']
        check(reservations_for_departure(DEP1) == 2,
              'duplicated request must create exactly one additional reservation')
        check(reservations_for_request(rid) == 1, 'one reservation per requestId, even duplicated on the wire')
        check(places(DEP1) == CAPACITY1 - 2, 'one seat per booking, not one per datagram')
        sock.close()
        return booking
    finally:
        proxy.stop()


def scenario_cancel(address, token1, booking1, booking2):
    proxy = FaultProxy(address, duplicate_request=1)
    proxy.start()
    try:
        sock = new_socket()
        rid = track(str(uuid4()))
        payload = {'bookingId': booking2['id']}
        message = encode_request(rid, 'CANCEL_BOOKING', token1, payload)
        sock.sendto(message, proxy.address())
        sock.settimeout(2.0)
        response = None
        deadline = time.monotonic() + 2.0
        while time.monotonic() < deadline:
            try:
                data, _ = sock.recvfrom(4096)
            except socket.timeout:
                break
            document = json.loads(data.decode('utf-8'))
            if document.get('requestId') == rid and document.get('ok') is True:
                response = document
                break
        time.sleep(0.3)
        check(response is not None and response['data']['booking']['status'] == 'CANCELLED',
              'duplicated cancel must return CANCELLED')
        check(response['data']['booking']['id'] == booking2['id'], 'cancel must target the same booking')
        check(isinstance(response['data']['booking'].get('cancelledAt'), str),
              'cancel response must carry cancelledAt')
        check(places(DEP1) == CAPACITY1 - 1,
              'duplicated cancel must return exactly one seat')

        # Same requestId replayed in clear, then a new requestId on the already cancelled booking.
        _, replay = request(sock, address, 'CANCEL_BOOKING', payload, token1, request_id=rid)
        check(replay.get('ok') is True and replay['data']['booking']['status'] == 'CANCELLED',
              'cancel replay must succeed with CANCELLED')
        _, again = request(sock, address, 'CANCEL_BOOKING', payload, token1)
        check(again.get('ok') is True and again['data']['booking']['status'] == 'CANCELLED',
              'second cancel with a new requestId must stay CANCELLED')
        check(places(DEP1) == CAPACITY1 - 1, 'no extra seat returned on replay')
        check(reservation_status(booking2['id']) == 'CANCELLED',
              'database status must be CANCELLED')

        # Cancel the first booking too, so the fixture returns to full capacity.
        _, first = request(sock, address, 'CANCEL_BOOKING', {'bookingId': booking1['id']}, token1)
        check(first.get('ok') is True, 'first booking cancel failed')
        check(places(DEP1) == CAPACITY1, 'both bookings cancelled -> full capacity restored')
        sock.close()
    finally:
        proxy.stop()


def scenario_last_seat(address, token1, token2):
    barrier = threading.Barrier(2)
    results = {}

    def book(name, token):
        sock = new_socket(3.0)
        try:
            barrier.wait(5)
            _, response = request(sock, address, 'CREATE_BOOKING',
                                  {'departureId': DEP2, 'tarifId': TARIF2}, token, timeout=3.0)
            results[name] = response
        finally:
            sock.close()

    threads = [
        threading.Thread(target=book, args=('a', token1)),
        threading.Thread(target=book, args=('b', token2)),
    ]
    for thread in threads:
        thread.start()
    for thread in threads:
        thread.join(5)
    check(len(results) == 2, 'both concurrent travelers must receive a response')
    ok = [r for r in results.values() if r.get('ok') is True]
    refused = [r for r in results.values() if r.get('ok') is False]
    check(len(ok) == 1 and len(refused) == 1,
          'expected one success and one refusal, got: ' + json.dumps(results))
    check(refused[0]['error']['code'] == 'NO_CAPACITY',
          'refusal must be NO_CAPACITY, got: ' + json.dumps(refused[0]))
    check(isinstance(refused[0]['error'].get('message'), str) and refused[0]['error']['message'],
          'error contract requires a message')
    check(reservations_for_departure(DEP2) == 1, 'exactly one reservation on the last seat')
    check(places(DEP2) == 0, 'last seat must be taken exactly once')
    booking = ok[0]['data']['booking']
    check(booking['departureId'] == DEP2 and booking['tarifId'] == TARIF2, 'last-seat booking mismatch')


def main():
    passed = 0

    def test(name, body):
        nonlocal passed
        body()
        passed += 1
        print('PASS ' + name)

    print('Preparing JDK build and PostgreSQL fixtures...')
    classpath = ensure_dependencies()
    java, build = compile_server(classpath)
    prepare_fixtures()
    port = free_udp_port()
    address = ('127.0.0.1', port)
    proc = log = None
    try:
        proc, log = start_server(java, build, classpath, port)
        sock1, token1 = login(address, 'voyageur1@allgo-demo.cm')
        sock2, token2 = login(address, 'voyageur2@allgo-demo.cm')
        sock1.close()
        sock2.close()
        state = {}

        test('T04 perte de la premiere reponse CREATE_BOOKING : rejeu identique = 1 reservation',
             lambda: state.setdefault('booking1', scenario_loss(address, token1)))
        test('T05 doublon volontaire CREATE_BOOKING sur le fil : 1 reservation, 1 place',
             lambda: state.setdefault('booking2', scenario_duplicate(address, token1)))
        test('T06 CANCEL_BOOKING idempotent (doublon, rejeu, nouvel UUID) : 1 seule place rendue',
             lambda: scenario_cancel(address, token1, state['booking1'], state['booking2']))
        test('T07 2 clients sur la derniere place : 1 succes + 1 NO_CAPACITY',
             lambda: scenario_last_seat(address, token1, token2))
        print(f'ALL PASS: {passed} MVP UDP flow scenarios')
        check(passed == 4, 'scenario count mismatch')
    finally:
        if proc is not None:
            proc.terminate()
            try:
                proc.wait(timeout=5)
            except subprocess.TimeoutExpired:
                proc.kill()
        if log is not None:
            log.close()
        try:
            cleanup_fixtures()
        except Exception as error:  # noqa: BLE001 - cleanup must not hide the test result
            print('WARNING cleanup failed: ' + str(error), file=sys.stderr)


if __name__ == '__main__':
    main()
