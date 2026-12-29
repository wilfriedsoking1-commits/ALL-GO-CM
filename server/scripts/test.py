#!/usr/bin/env python3
"""Compile et execute les tests d'integration du serveur metier M2."""
from pathlib import Path
import hashlib
import json
import os
import shutil
import subprocess
import sys
import urllib.request

ROOT = Path(__file__).resolve().parents[2]


def ensure_pg_jar():
    server_dir = ROOT / 'server'
    lock = json.loads((server_dir / 'dependencies.lock.json').read_text(encoding='utf-8'))
    deps = server_dir / '.deps'
    deps.mkdir(exist_ok=True)
    jar = deps / f"postgresql-{lock['version']}.jar"
    if not jar.exists() or hashlib.sha256(jar.read_bytes()).hexdigest() != lock['sha256']:
        with urllib.request.urlopen(lock['repository'], timeout=60) as response:
            data = response.read(3 * 1024 * 1024 + 1)
        if len(data) > 3 * 1024 * 1024 or hashlib.sha256(data).hexdigest() != lock['sha256']:
            raise ValueError('PostgreSQL JDBC checksum or size mismatch')
        tmp = jar.with_suffix('.download')
        try:
            tmp.write_bytes(data)
            os.replace(tmp, jar)
        finally:
            tmp.unlink(missing_ok=True)
    return jar


def main():
    pg_jar = ensure_pg_jar()
    jackson_jar = ROOT / 'protocol/.deps/jackson-core-2.23.0.jar'
    dtls_jars = sorted((ROOT / 'dtls/.deps').glob('*.jar'))
    if not jackson_jar.exists() or not dtls_jars:
        subprocess.run([sys.executable, str(ROOT / 'protocol/scripts/test.py')],
                       cwd=ROOT, check=True, timeout=240)
        dtls_jars = sorted((ROOT / 'dtls/.deps').glob('*.jar'))

    javac, java = shutil.which('javac'), shutil.which('java')
    if not javac or not java:
        raise RuntimeError('JDK 17+ with javac and java in PATH required')

    classpath = os.pathsep.join(map(str, [pg_jar, jackson_jar, *dtls_jars]))
    sources = []
    for directory in [
        'common/src/main/java',
        'dtls/src/main/java',
        'protocol/src/main/java',
        'server/src/main/java',
        'server/src/test/java',
    ]:
        sources.extend(sorted((ROOT / directory).rglob('*.java')))

    build = ROOT / 'server/build'
    build.mkdir(exist_ok=True)
    subprocess.run([javac, '--release', '17', '-encoding', 'UTF-8', '-cp', classpath,
                    '-d', str(build), *map(str, sources)], cwd=ROOT, check=True, timeout=90)
    subprocess.run([java, '-cp', str(build) + os.pathsep + classpath,
                    'cm.allgo.server.ServerIntegrationTests'], cwd=ROOT, check=True, timeout=180)


if __name__ == '__main__':
    main()
