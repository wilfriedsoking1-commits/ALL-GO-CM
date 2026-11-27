#!/usr/bin/env python3
"""Small local tripwire, not a complete secret scanner or security audit."""
from pathlib import Path
import re
import subprocess
import sys

PRIVATE_HEADER = re.compile(r'-----BEGIN (?:[A-Z0-9]+ )*PRIVATE KEY-----')
PROVIDER_TOKEN = re.compile(r'(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,})')
IGNORED_EXAMPLES = ['.env', 'dtls/.lab/server.p12', 'dtls/.lab/server-password.txt',
                    'dtls/.deps/library.jar', 'protocol/.deps/library.jar', 'common/build/Test.class']

def findings(root):
    root = Path(root)
    errors = []
    for example in IGNORED_EXAMPLES:
        result = subprocess.run(['git', 'check-ignore', '--no-index', '-q', example], cwd=root,
                                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        if result.returncode != 0:
            errors.append((example, 'expected ignore rule missing'))
    result = subprocess.run(['git', 'ls-files', '-z', '--cached', '--others', '--exclude-standard'],
                            cwd=root, check=True, stdout=subprocess.PIPE)
    for name in sorted(set(result.stdout.decode('utf-8').split('\0')) - {''}):
        relative = Path(name)
        if (relative.name == '.env' or relative.name == 'server-password.txt'
                or relative.suffix.lower() in {'.p12', '.pfx', '.jks', '.key', '.pem'}
                or any(part in {'.lab', '.deps', 'build'} for part in relative.parts)):
            errors.append((name, 'private/generated material included in Git'))
            continue
        file = root / relative
        if not file.is_file() or file.is_symlink():
            continue
        data = file.read_bytes()
        if len(data) > 1024 * 1024 or b'\0' in data:
            continue  # A documented basic text check, not a binary scanner.
        text = data.decode('utf-8', errors='replace')
        if PRIVATE_HEADER.search(text) or PROVIDER_TOKEN.search(text):
            errors.append((name, 'potential credential material; inspect locally'))
    return errors

def main():
    root = Path(__file__).resolve().parents[1]
    errors = findings(root)
    for path, reason in errors:
        print(f'FAIL {path}: {reason}')  # Never print matching secret content.
    if errors:
        return 1
    print('PASS basic credential and Git-ignore guard (not a complete secret scan)')
    return 0

if __name__ == '__main__':
    sys.exit(main())
