#!/usr/bin/env python3
"""One cross-platform command for all independent Java security checks.

Scenario totals are counted from the "ALL PASS: N <suite>" line printed by each
suite, instead of being hardcoded. A suite that runs twice aborts the command,
so the final total can never count the same scenarios twice.
"""
from pathlib import Path
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
SUITES = {}
GUARD_TESTS = []


def run(*command, timeout=180):
    result = subprocess.run(list(map(str, command)), cwd=ROOT, timeout=timeout,
                            capture_output=True, text=True)
    if result.stdout:
        print(result.stdout, end='')
    if result.stderr:
        print(result.stderr, end='', file=sys.stderr)
    result.check_returncode()
    for count, label in re.findall(r'^ALL PASS: (\d+) (.+)$', result.stdout, re.M):
        if label in SUITES:
            raise SystemExit('Suite reported twice, refusing to double count: ' + label)
        SUITES[label] = int(count)
    ran = re.search(r'^Ran (\d+) tests?', result.stderr, re.M)
    if ran:
        GUARD_TESTS.append(int(ran.group(1)))
    return result


def run_fault_proxy():
    """Runs the UDP loss/duplicate harness self-tests and keeps them out of the Java total."""
    result = subprocess.run([sys.executable, str(ROOT / 'scripts/test_udp_fault_proxy.py')],
                            cwd=ROOT, timeout=120, capture_output=True, text=True)
    if result.stdout:
        print(result.stdout, end='')
    if result.stderr:
        print(result.stderr, end='', file=sys.stderr)
    result.check_returncode()
    found = re.search(r'^ALL PASS: (\d+) UDP fault-injection proxy scenarios$', result.stdout, re.M)
    if not found:
        raise SystemExit('Fault proxy suite did not report its scenario count')
    return int(found.group(1))


def main():
    run(sys.executable, ROOT / 'scripts/test_security_guard.py')
    run(sys.executable, ROOT / 'scripts/security_guard.py')
    proxy_scenarios = run_fault_proxy()
    javac, java = shutil.which('javac'), shutil.which('java')
    if not javac or not java:
        raise RuntimeError('JDK 17+ must provide javac and java in PATH')
    sources = sorted((ROOT / 'common/src').rglob('*.java'))
    build = ROOT / 'common/build'
    build.mkdir(exist_ok=True)
    run(javac, '--release', '17', '-encoding', 'UTF-8', '-d', build, *sources)
    for suite in ['cm.allgo.NetworkSecurityTests', 'cm.allgo.SecurityComponentsTests']:
        run(java, '-cp', build, suite)
    # Also runs the DTLS suite and the two protocol suites, once each.
    run(sys.executable, ROOT / 'protocol/scripts/test.py', timeout=360)
    for label, count in SUITES.items():
        print(f'  {label}: {count}')
    total = sum(SUITES.values())
    print(f'PASS independent security checks: {total} Java scenarios in {len(SUITES)} suites, '
          f'{sum(GUARD_TESTS)} guard tests and {proxy_scenarios} UDP fault-injection proxy scenarios')
    print('Android, PostgreSQL, reservation transactions and the business multi-client server '
          'are NOT validated by this command.')


if __name__ == '__main__':
    main()
