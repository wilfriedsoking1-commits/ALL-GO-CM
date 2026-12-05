#!/usr/bin/env python3
"""Self-tests for the UDP fault proxy, using a real loopback echo server.

Each scenario proves one documented fault mode of docs/integration/plan-tests.md, so the
harness can be trusted before it is pointed at the business server (M2/B04).
"""
from pathlib import Path
import socket
import sys
import threading
import time

sys.path.insert(0, str(Path(__file__).resolve().parent))
from udp_fault_proxy import FaultProxy  # noqa: E402

passed = 0


class EchoServer:
    """Minimal UDP server that records every request and echoes it back once."""

    def __init__(self):
        self.socket = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.socket.bind(('127.0.0.1', 0))
        self.socket.settimeout(0.05)
        self.received = []
        self._stopped = False
        self._thread = threading.Thread(target=self._run, name='echo-server', daemon=True)
        self._thread.start()

    def address(self):
        return self.socket.getsockname()

    def _run(self):
        while not self._stopped:
            try:
                data, client = self.socket.recvfrom(65535)
            except socket.timeout:
                continue
            except OSError:
                return
            self.received.append(data)
            try:
                self.socket.sendto(b'ECHO:' + data, client)
            except OSError:
                return

    def stop(self):
        self._stopped = True
        self.socket.close()
        self._thread.join(1)

    def __enter__(self):
        return self

    def __exit__(self, *_):
        self.stop()


def check(ok, message):
    if not ok:
        raise AssertionError(message)


def test(name, body):
    global passed
    body()
    passed += 1
    print('PASS ' + name)


def client(timeout=1.0):
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.bind(('127.0.0.1', 0))
    sock.settimeout(timeout)
    return sock


def roundtrip(sock, proxy, payload, timeout=1.5):
    sock.sendto(payload, proxy.address())
    sock.settimeout(timeout)
    data, _ = sock.recvfrom(65535)
    return data


def main():
    def transparent_forwarding():
        with EchoServer() as server, FaultProxy(server.address()) as proxy, client() as sock:
            payload = b'PING 838ef290-9312-4f61-8fd6-bd3f0f4e26ef'
            check(roundtrip(sock, proxy, payload) == b'ECHO:' + payload, 'payload altered')
            check(server.received == [payload], 'request not forwarded exactly once')
            check(proxy.stats['requests'] == 1 and proxy.stats['responses'] == 1, 'stats wrong')

    def first_response_dropped():
        with EchoServer() as server, FaultProxy(server.address(), drop_first_response=True) as proxy, client() as sock:
            sock.sendto(b'first', proxy.address())
            sock.settimeout(0.4)
            try:
                sock.recvfrom(65535)
                raise AssertionError('dropped response was delivered')
            except socket.timeout:
                pass
            check(roundtrip(sock, proxy, b'second') == b'ECHO:second', 'retry not answered')
            check(proxy.stats['responses_dropped'] == 1, 'drop not counted exactly once')
            check(len(server.received) == 2, 'server did not see both requests')

    def duplicated_request_reaches_server_twice():
        with EchoServer() as server, FaultProxy(server.address(), duplicate_request=1) as proxy, client() as sock:
            check(roundtrip(sock, proxy, b'BOOK-ONE') == b'ECHO:BOOK-ONE', 'reply lost')
            deadline = time.monotonic() + 1.0
            while len(server.received) < 2 and time.monotonic() < deadline:
                time.sleep(0.02)
            check(server.received == [b'BOOK-ONE', b'BOOK-ONE'], 'duplicate request not identical')
            check(proxy.stats['requests_duplicated'] == 1, 'duplicate not counted')

    def delayed_response():
        with EchoServer() as server, FaultProxy(server.address(), delay_response_ms=300) as proxy, client() as sock:
            started = time.monotonic()
            check(roundtrip(sock, proxy, b'SLOW') == b'ECHO:SLOW', 'delayed reply lost')
            elapsed = time.monotonic() - started
            check(elapsed >= 0.25, f'delay not applied: {elapsed:.3f}s')

    def duplicated_response():
        with EchoServer() as server, FaultProxy(server.address(), duplicate_response=True) as proxy, client() as sock:
            sock.sendto(b'TWICE', proxy.address())
            first, _ = sock.recvfrom(65535)
            second, _ = sock.recvfrom(65535)

            check(first == b'ECHO:TWICE' and second == b'ECHO:TWICE', 'duplicate differs')

            deadline = time.monotonic() + 1.0
            while proxy.stats['responses_duplicated'] < 1 and time.monotonic() < deadline:
                time.sleep(0.01)

            check(proxy.stats['responses_duplicated'] == 1, 'duplicate not counted')

    def oversized_datagram_forwarded_intact():
        with EchoServer() as server, FaultProxy(server.address()) as proxy, client() as sock:
            payload = bytes(range(256)) * 8  # 2048 bytes, above the 1200 application bound
            check(roundtrip(sock, proxy, payload) == b'ECHO:' + payload, 'large payload altered')

    test('transparent forwarding preserves bytes exactly', transparent_forwarding)
    test('first response dropped, identical retry answered', first_response_dropped)
    test('request duplicated identically to the server', duplicated_request_reaches_server_twice)
    test('response delayed by the configured time', delayed_response)
    test('response delivered twice on demand', duplicated_response)
    test('oversized datagram forwarded intact', oversized_datagram_forwarded_intact)
    print(f'ALL PASS: {passed} UDP fault-injection proxy scenarios')
    return 0


if __name__ == '__main__':
    sys.exit(main())
