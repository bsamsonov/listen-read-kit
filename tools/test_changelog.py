import unittest

import check_docs


class ChangelogTest(unittest.TestCase):
    def test_a_version_says_what_an_app_has_to_do(self):
        text = '# Changelog\n\n## Unreleased\n\n- a\n\n## 0.10.0 (2026-12-25)\n\n- a\n\n### What an app has to do\n\n- Nothing.\n\n' \
               '## 0.9.0\n\n- a\n\n### What an app has to do\n\n## 0.8.0\n\n- a\n\n## 0.7.1\n\n- a\n'
        self.assertEqual(['Unreleased', '0.9.0', '0.8.0'], check_docs.silent_versions(text))


if __name__ == '__main__':
    unittest.main()
