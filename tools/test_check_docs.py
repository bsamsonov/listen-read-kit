import contextlib
import io
import tempfile
import unittest
from pathlib import Path

import check_docs
import check_internal

SIGNATURES = """# note

public final class io.github.bsamsonov.listenreadkit.core.Card
    public static final int MAX = 3
    public final String word
    public Card(String)
    public String text(int) throws java.io.IOException

resources
    color kit_text
"""


class DocsTest(unittest.TestCase):
    def test_a_block_is_found_whatever_its_indentation(self):
        text = '```java\nint a;\n\nint b;\n```\n```java\nint b;\nint a;\n```\n```sh\nls\n```\n'
        self.assertEqual(['int b;'], check_docs.loose_blocks(text, ['class A {\n    int a;\n    int b;\n}']))

    def test_names_of_inline_code_only(self):
        self.assertEqual(['gone'], check_docs.unknown_names('`Card.gone(int)` other\n```java\nmissing();\n```\n', {'Card', 'int'}))

    def test_links(self):
        file = Path(check_docs.__file__)
        text = '# One `two`, three\n[a](#one-two-three) [b](#four) [c](check_docs.py) [d](none.md) [e](https://example.com/x)'
        self.assertEqual(['#four', 'none.md'], check_docs.broken_links(file, text))

    def test_members_without_a_description(self):
        self.assertEqual(['core.md: Card.MAX', 'core.md: Card.text'],
                         check_docs.undescribed(SIGNATURES, lambda module: {'Card', 'word'}))


    def test_a_record_is_described_with_its_components(self):
        record = ('public record io.github.bsamsonov.listenreadkit.ui.Source.Result('
                  'io.github.bsamsonov.listenreadkit.core.WordDict.Entry entry, java.util.Map<String, String> notes)\n')
        self.assertEqual(['ui.md: Source.Result', 'ui.md: Source.Result.entry', 'ui.md: Source.Result.notes'],
                         [p.replace('Source.Result.Result', 'Source.Result') for p in check_docs.undescribed(record, lambda module: set())])

    def test_a_member_of_another_type_is_not_enough(self):
        self.assertEqual(['Card.open'], check_docs.lost_members('`Card.open()` `Card.text(1)` `Book.open`', SIGNATURES))


class InternalTest(unittest.TestCase):
    CLASSES = {'Retry': 'io.github.bsamsonov.listenreadkit.core'}

    def test_the_mark_is_found(self):
        source = '/** Doc. */\n@Internal\npublic final class Retry {\n    public static class Inner {}\n}\n'
        self.assertEqual(['Retry'], check_internal.INTERNAL.findall(source))
        self.assertEqual([], check_internal.INTERNAL.findall('public final class Card {}'))

    def test_imports_full_names_and_stars(self):
        core = 'io.github.bsamsonov.listenreadkit.core.'
        self.assertEqual([(1, 'Retry')], check_internal.uses(f'import {core}Retry;\nRetry.run();', self.CLASSES))
        self.assertEqual([(2, 'Retry')], check_internal.uses(f'import {core}*;\nRetry.run();\n// Retry', self.CLASSES))
        self.assertEqual([], check_internal.uses(f'import {core}*;\nimport com.example.Retry;\nRetry.run();', self.CLASSES))
        self.assertEqual([], check_internal.uses('import com.example.Retry;\nRetry.run();', self.CLASSES))

    def test_internal_uses_need_sources(self):
        with self.assertRaises(SystemExit) as stop:
            check_internal.main(['no-such-folder'])
        self.assertIn('no-such-folder', str(stop.exception.code))

    def test_internal_uses_in_one_file(self):
        with tempfile.TemporaryDirectory() as folder:
            file = Path(folder, 'App.java')
            name, package = next(iter(check_internal.internal_classes().items()))
            file.write_text(f'import {package}.{name};\n', encoding='utf-8')
            with contextlib.redirect_stdout(io.StringIO()) as out:
                self.assertEqual(1, check_internal.main([str(file)]))
        self.assertIn(name, out.getvalue())


if __name__ == '__main__':
    unittest.main()
