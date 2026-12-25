import contextlib
import io
import re
import tempfile
import unittest
from pathlib import Path

import check_app
import check_internal

CALLS = ''.join(f'card.{c}();\n' for c in check_app.HOST_CALLS)


class AppTest(unittest.TestCase):
    def test_a_card_which_gets_all_calls(self):
        self.assertEqual([], check_app.missing_calls('card = new WordCard(this, null, config);\n' + CALLS))
        self.assertEqual([], check_app.missing_calls('return new WordCard(this, null, config);\n' + CALLS))
        self.assertEqual([], check_app.missing_calls('class Other { void onStart() { super.onStart(); } }'))

    def test_a_forgotten_call(self):
        text = 'WordCard card = new WordCard(this, null, config);\n' + CALLS.replace('card.onBack();', 'if (card.isOpen()) card.close();')
        self.assertEqual(['onBack'], check_app.missing_calls(text))

    def test_the_layout_around_the_card_may_call_it(self):
        text = 'card = new WordCard(this, null, config);\n' + CALLS.replace('card.setLowRoom();', '')
        self.assertEqual(['setLowRoom'], check_app.missing_calls(text))
        self.assertEqual([], check_app.missing_calls(text, 'activity.card.setLowRoom(low);'))
        self.assertEqual([], check_app.missing_calls(text, 'panel.setLowRoom(low);'))
        self.assertEqual(['setLowRoom'], check_app.missing_calls(text, 'player.onStart();'))

    def test_calls_of_others_and_comments_do_not_count(self):
        text = 'card = new WordCard(this, null, config);\n' + CALLS.replace('card.onStart();', 'super.onStart(); player.onStart();') \
            .replace('card.onStop();', '// card.onStop();\n/* card.onStop(); */')
        self.assertEqual(['onStart', 'onStop'], check_app.missing_calls(text))
        self.assertEqual(['onStart'], check_app.missing_calls(
            'return new WordCard(this, null, config);\n' + CALLS.replace('card.onStart();', 'super.onStart();')))

    def test_the_calls_are_in_the_api_and_in_the_readme(self):
        signatures = (check_internal.KIT / 'docs/api/signatures.txt').read_text(encoding='utf-8')
        card = signatures.partition('listenreadkit.ui.WordCard extends')[2].partition('\n\n')[0]
        readme = (check_internal.KIT / 'README.md').read_text(encoding='utf-8')
        table = readme.partition('\n## Connecting the word card\n')[2].partition('\n## ')[0]
        for call in check_app.HOST_CALLS:
            self.assertRegex(card, rf'\b{call}\(')
            self.assertRegex(table, rf'`(?:card\.)?{call}\b')

    def test_one_activity_does_not_answer_for_another(self):
        with tempfile.TemporaryDirectory() as folder, contextlib.redirect_stdout(io.StringIO()) as out:
            for name, calls in ('A', CALLS), ('B', CALLS.replace('card.onBack();', 'card.close();')):
                Path(folder, name + '.java').write_text('card = new WordCard(this, null, config);\n' + calls, encoding='utf-8')
            self.assertEqual(1, check_app.main([folder]))
        self.assertEqual(['B.java: WordCard.onBack is not called'], re.findall(r'\w+\.java: WordCard\.\w+ is not called', out.getvalue()))

    def test_both_checks_run(self):
        with tempfile.TemporaryDirectory() as folder, contextlib.redirect_stdout(io.StringIO()) as out:
            Path(folder, 'A.java').write_text('import io.github.bsamsonov.listenreadkit.core.Whitespace;\nclass A {}\n', encoding='utf-8')
            Path(folder, 'B.java').write_text('class B { Object card = new WordCard(null, null, null); }\n', encoding='utf-8')
            self.assertEqual(1, check_app.main([folder]))
        self.assertEqual(1, len(re.findall('Whitespace is internal', out.getvalue())))
        self.assertEqual(len(check_app.HOST_CALLS), len(re.findall('is not called', out.getvalue())))


if __name__ == '__main__':
    unittest.main()
