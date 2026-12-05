import os
from pathlib import Path
import subprocess
import tempfile
import unittest
import security_guard

class GuardTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        subprocess.run(['git', 'init', '-q', str(self.root)], check=True)
        (self.root / '.gitignore').write_text('.env\n*.p12\n*.key\ndtls/.lab/\ndtls/.deps/\nprotocol/.deps/\nbuild/\n', encoding='utf-8')
    def tearDown(self):
        self.temp.cleanup()
    def force_add(self, path, content):
        file = self.root / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(content, encoding='utf-8')
        subprocess.run(['git', 'add', '-f', path], cwd=self.root, check=True)
    def test_clean_repository(self):
        self.assertEqual(security_guard.findings(self.root), [])
    def test_force_added_environment(self):
        self.force_add('.env', 'DEMO_ONLY=true')
        self.assertTrue(any(p == '.env' for p, _ in security_guard.findings(self.root)))
    def test_force_added_private_file(self):
        self.force_add('dtls/.lab/server.p12', 'synthetic disposable fixture')
        self.force_add('dtls/trusted-ca.pem', 'synthetic disposable fixture')
        findings = security_guard.findings(self.root)
        self.assertTrue(any(p.endswith('.p12') for p, _ in findings))
        # A laboratory CA bundle (.pem) must be caught too, not only key stores.
        self.assertTrue(any(p.endswith('.pem') for p, _ in findings))
    def test_private_header_in_source(self):
        self.force_add('accident.txt', '-----BEGIN ' + 'PRIVATE KEY-----\nsynthetic fixture')
        findings = security_guard.findings(self.root)
        self.assertTrue(any(p == 'accident.txt' for p, _ in findings))
        self.assertNotIn('synthetic fixture', str(findings))
    def test_provider_token_shape(self):
        self.force_add('accident.txt', 'gh' + 'p_' + 'A' * 36)  # Public fake token, assembled only for test.
        self.assertTrue(any(p == 'accident.txt' for p, _ in security_guard.findings(self.root)))
    def test_missing_ignore_rule(self):
        (self.root / '.gitignore').write_text('', encoding='utf-8')
        self.assertTrue(any('ignore rule' in reason for _, reason in security_guard.findings(self.root)))

if __name__ == '__main__':
    unittest.main(verbosity=2)
