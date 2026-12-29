#!/usr/bin/env python3
"""Fetch SHA-256-locked official Maven artifacts, compile with JDK 17+, run DTLS tests."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import urllib.request

ROOT = Path(__file__).resolve().parents[2]
MODULE = ROOT / 'dtls'

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--prepare-lab', action='store_true')
    args = parser.parse_args()
    lock = json.loads((MODULE / 'dependencies.lock.json').read_text(encoding='utf-8'))
    repository = 'https://repo.maven.apache.org/maven2/org/bouncycastle'
    if lock['repository'] != repository:
        raise ValueError('Unexpected dependency repository')
    deps = MODULE / '.deps'
    deps.mkdir(exist_ok=True)
    jars = []
    for entry in lock['dependencies']:
        artifact, version = entry['artifact'], entry['version']
        if artifact not in {'bcprov-jdk18on', 'bcutil-jdk18on', 'bctls-jdk18on', 'bcpkix-jdk18on'}:
            raise ValueError('Unexpected artifact')
        if not all(c.isdigit() or c == '.' for c in version):
            raise ValueError('Unexpected version')
        jar = deps / f'{artifact}-{version}.jar'
        if not jar.exists() or hashlib.sha256(jar.read_bytes()).hexdigest() != entry['sha256']:
            request = urllib.request.Request(f'{repository}/{artifact}/{version}/{jar.name}')
            with urllib.request.urlopen(request, timeout=60) as response:
                data = response.read(20 * 1024 * 1024 + 1)
            if len(data) > 20 * 1024 * 1024:
                raise ValueError('Artifact exceeds download bound')
            if hashlib.sha256(data).hexdigest() != entry['sha256']:
                raise ValueError('Dependency checksum mismatch: ' + jar.name)
            with tempfile.NamedTemporaryFile(dir=deps, delete=False) as output:
                temporary = Path(output.name)
                output.write(data)
            try:
                os.replace(temporary, jar)
            finally:
                temporary.unlink(missing_ok=True)
        jars.append(str(jar))
    javac, java = shutil.which('javac'), shutil.which('java')
    if not javac or not java:
        raise RuntimeError('JDK 17+ required: javac and java must be in PATH')
    build = MODULE / 'build'
    build.mkdir(exist_ok=True)
    sources = [ROOT / 'common/src/main/java/cm/allgo/network/UdpTransport.java']
    for directory in ['src/main/java', 'src/test/java']:
        sources.extend(sorted((MODULE / directory).rglob('*.java')))
    classpath = os.pathsep.join(jars)
    subprocess.run([javac, '--release', '17', '-encoding', 'UTF-8', '-cp', classpath,
                    '-d', str(build), *map(str, sources)], check=True, timeout=60)
    for suite in ['cm.allgo.dtls.DtlsIntegrationTests', 'cm.allgo.dtls.DtlsMultiServerTests']:
        subprocess.run([java, '-cp', str(build) + os.pathsep + classpath, suite],
                       check=True, timeout=120)
    if args.prepare_lab:
        subprocess.run([java, '-cp', str(build) + os.pathsep + classpath,
                        'cm.allgo.dtls.LabIdentityTool', str(MODULE / '.lab')], check=True, timeout=30)

if __name__ == '__main__':
    main()
