#!/usr/bin/env python3
"""Checks the Java sources of an app against what the kit expects of it. Run it in the tests of the app, with all its source folders.

    python3 kit/tools/check_app.py app/src

1. The app uses no internal class of the kit, see check_internal.py.
2. An activity with a WordCard forwards to it what the card has to know of: HOST_CALLS.
"""

import re
import sys
from pathlib import Path

import check_internal

# From "Connecting the word card" in README.md
HOST_CALLS = ('onBack', 'onStart', 'onStop', 'onDestroy', 'onRequestPermissionsResult', 'setLowRoom')
COMMENT = re.compile(r'"(?:\\.|[^"\\\n])*"|/\*.*?\*/|//[^\n]*', re.S)
CREATED = re.compile(r'(?:\b(\w+)\s*=\s*)?\bnew\s+(?:[\w.]+\.)?WordCard\s*\(')

ANY = r'\b(?!super\b|this\b)\w+(?:\(\))?'


def missing_calls(text, others=''):
    """The calls nobody makes on the card this file creates. {others}: the files without a card of their own, such as the layout around it."""
    code, others = (COMMENT.sub(lambda m: m[0] if m[0].startswith('"') else ' ', t) for t in (text, others))
    missing = []
    for card in sorted({m.group(1) or '' for m in CREATED.finditer(code)}):
        # A card without a name of its own: any receiver but the activity itself
        receiver = rf'\b{card}' if card else ANY
        for call in HOST_CALLS:
            # Only a WordCard has setLowRoom, whatever the layout around it calls the card.
            other = ANY if call == 'setLowRoom' else receiver
            if not any(re.search(rf'{who}\s*(?:\.|::)\s*{call}\b', where) for who, where in ((receiver, code), (other, others))):
                missing.append(call)
    return missing


def main(folders):
    result = check_internal.main(folders)
    texts = {file: file.read_text(encoding='utf-8') for folder in folders
             for file in ([Path(folder)] if Path(folder).is_file() else sorted(Path(folder).rglob('*.java')))}
    for file, text in texts.items():
        for call in missing_calls(text, '\n'.join(t for t in texts.values() if not CREATED.search(t))):
            print(f'{file}: WordCard.{call} is not called, see "Connecting the word card" in the README of the kit')
            result = 1
    return result


if __name__ == '__main__':
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    sys.exit(main(sys.argv[1:]))
