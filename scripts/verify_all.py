#!/usr/bin/env python3
"""One cross-platform command for all independent Java security checks."""
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]

def run(*command, timeout=180):
    subprocess.run(list(map(str, command)), cwd=ROOT, check=True, timeout=timeout)

def main():
    run(sys.executable, ROOT / 'scripts/test_security_guard.py')
    run(sys.executable, ROOT / 'scripts/security_guard.py')
    javac, java = shutil.which('javac'), shutil.which('java')
    if not javac or not java:
        raise RuntimeError('JDK 17+ must provide javac and java in PATH')
    sources = sorted((ROOT / 'common/src').rglob('*.java'))
    build = ROOT / 'common/build'
    build.mkdir(exist_ok=True)
    run(javac, '--release', '17', '-encoding', 'UTF-8', '-d', build, *sources)
    for suite in ['cm.allgo.NetworkSecurityTests', 'cm.allgo.SecurityComponentsTests']:
        run(java, '-cp', build, suite)
    run(sys.executable, ROOT / 'protocol/scripts/test.py', timeout=360)
    print('PASS independent security checks: 76 Java scenarios and 6 guard tests')
    print('Android, PostgreSQL, reservation transactions and multi-client server are NOT validated by this command.')

if __name__ == '__main__':
    main()
