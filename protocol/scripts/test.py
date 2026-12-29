#!/usr/bin/env python3
"""Compile strict JSON and run protocol + DTLS/login fixture integration tests."""
from pathlib import Path
import hashlib
import json
import os
import shutil
import subprocess
import sys
import urllib.request

ROOT = Path(__file__).resolve().parents[2]

def main():
    # Also verifies the locked DTLS dependencies and its 12 scenarios.
    subprocess.run([sys.executable, str(ROOT / 'dtls/scripts/test.py')], cwd=ROOT, check=True, timeout=240)
    module = ROOT / 'protocol'
    lock = json.loads((module / 'dependency.lock.json').read_text(encoding='utf-8'))
    if lock['artifact'] != 'com.fasterxml.jackson.core:jackson-core' or lock['version'] != '2.23.0':
        raise ValueError('Unexpected Jackson dependency')
    deps = module / '.deps'
    deps.mkdir(exist_ok=True)
    jar = deps / 'jackson-core-2.23.0.jar'
    if not jar.exists() or hashlib.sha256(jar.read_bytes()).hexdigest() != lock['sha256']:
        with urllib.request.urlopen('https://repo.maven.apache.org/maven2/com/fasterxml/jackson/core/jackson-core/2.23.0/jackson-core-2.23.0.jar', timeout=60) as response:
            data = response.read(2 * 1024 * 1024 + 1)
        if len(data) > 2 * 1024 * 1024 or hashlib.sha256(data).hexdigest() != lock['sha256']:
            raise ValueError('Jackson checksum or size mismatch')
        temporary = jar.with_suffix('.download')
        try:
            temporary.write_bytes(data)
            os.replace(temporary, jar)
        finally:
            temporary.unlink(missing_ok=True)
    javac, java = shutil.which('javac'), shutil.which('java')
    if not javac or not java:
        raise RuntimeError('JDK 17+ with javac and java in PATH required')
    jars = [jar] + sorted((ROOT / 'dtls/.deps').glob('*.jar'))
    classpath = os.pathsep.join(map(str, jars))
    sources = []
    for directory in ['common/src/main/java', 'dtls/src/main/java', 'dtls/src/test/java',
                      'protocol/src/main/java', 'protocol/src/test/java']:
        sources.extend(sorted((ROOT / directory).rglob('*.java')))
    build = module / 'build'
    build.mkdir(exist_ok=True)
    subprocess.run([javac, '--release', '17', '-encoding', 'UTF-8', '-cp', classpath,
                    '-d', str(build), *map(str, sources)], check=True, timeout=60)
    for suite in ['cm.allgo.protocol.ProtocolTests', 'cm.allgo.dtls.SecureJsonFlowTests']:
        subprocess.run([java, '-cp', str(build) + os.pathsep + classpath, suite], check=True, timeout=90)

if __name__ == '__main__':
    main()
