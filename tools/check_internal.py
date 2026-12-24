#!/usr/bin/env python3
"""Finds the uses of the internal classes of the kit in the Java sources of an app.

    python3 kit/tools/check_internal.py app/src

Internal classes are public for the other modules of the kit only and carry @Internal: they may change in any version.
"""

import re
import sys
from pathlib import Path

KIT = Path(__file__).resolve().parent.parent
MODULES = ('core', 'text', 'anki', 'ui')
INTERNAL = re.compile(r'^@Internal\b(?:\s+@\w+(?:\([^)]*\))?)*\s+public\s[^{(]*?(?:class|record|interface|enum)\s+(\w+)', re.M)


def internal_classes(kit=KIT):
    """{name: package} of the classes marked @Internal."""
    found = {}
    for module in MODULES:
        for file in sorted((kit / module / 'src').rglob('*.java')):
            for name in INTERNAL.findall(file.read_text(encoding='utf-8')):
                found[name] = 'io.github.bsamsonov.listenreadkit.' + module
    return found


def uses(text, classes):
    """The (line number, class) pairs of one source file."""
    found = []
    for number, line in enumerate(text.splitlines(), 1):
        for name, package in classes.items():
            full = re.search(re.escape(package + '.' + name) + r'\b', line)
            other = re.search(rf'^import (?!{re.escape(package)}\.)[\w.]+\.{name};', text, re.M)
            starred = f'import {package}.*;' in text and not other and not line.lstrip().startswith(('*', '//', '/*')) \
                and re.search(rf'(?<![\w.]){name}\b', line)
            if full or starred:
                found.append((number, name))
    return found


def main(folders):
    classes = internal_classes()
    count = 0
    for folder in folders:
        files = [Path(folder)] if Path(folder).is_file() else sorted(Path(folder).rglob('*.java'))
        if not files:
            sys.exit(f'{folder}: no Java sources')
        for file in files:
            for number, name in uses(file.read_text(encoding='utf-8'), classes):
                print(f'{file}:{number}: {name} is internal to the kit')
                count += 1
    return 1 if count else 0


if __name__ == '__main__':
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    sys.exit(main(sys.argv[1:]))
