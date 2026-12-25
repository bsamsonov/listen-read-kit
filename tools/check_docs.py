#!/usr/bin/env python3
"""Checks README.md and docs/ against the kit: a renamed method or a moved heading must not stay in the text.

1. A java block is a run of lines of a file in docs/api/examples or example, which test.sh compiles.
2. A name in `inline code` exists in the kit, its examples or the Android platform; in `Type.member` the type has it.
3. A link inside the repository leads to a file and to a heading of it.
4. Every member in docs/api/signatures.txt is named in the file of its module.
5. README names the classes marked @Internal, no more and no less.
6. CHANGELOG.md says of each version since 0.8.0 what an app has to do when it moves to it, if only "Nothing".
"""

import re
import sys
import zipfile
from pathlib import Path

import check_internal

ROOT = check_internal.KIT
BLOCK = re.compile(r'^```(\w*)\n(.*?)^```', re.M | re.S)
MEMBER = re.compile(r'(\w+)(?:\(.*| = .*)?$')


def lines(text):
    return [line.strip() for line in text.splitlines() if line.strip()]


def loose_blocks(text, sources):
    """The java blocks which are not in any of the sources; indentation and empty lines do not count."""
    known = [lines(s) for s in sources]
    found = []
    for language, block in BLOCK.findall(text):
        want = lines(block)
        if language == 'java' and not any(want == s[i:i + len(want)] for s in known for i in range(len(s))):
            found.append(want[0])
    return found


def unknown_names(text, known):
    prose = BLOCK.sub('', text)
    names = {n for code in re.findall(r'`([^`\n]+)`', prose) for n in re.findall(r'[A-Za-z_]\w{2,}', code)}
    # `deck_` stands for all the names which begin so
    return sorted(n for n in names - known if not (n.endswith('_') and any(k.startswith(n) for k in known)))


def anchors(text):
    """The anchors GitHub gives to the headings."""
    heads = re.findall(r'^#+ (.+)$', BLOCK.sub('', text), re.M)
    return {re.sub(r'[^\w\- ]', '', h.lower()).replace(' ', '-') for h in heads}


def broken_links(file, text):
    found = []
    for link in re.findall(r'\]\(([^)\s]+)\)', BLOCK.sub('', text)):
        if '://' in link:
            continue
        path, _, anchor = link.partition('#')
        target = (file.parent / path).resolve() if path else file
        if not target.exists() or anchor and anchor not in anchors(target.read_text(encoding='utf-8') if path else text):
            found.append(link)
    return found


def members(signatures):
    """(module, type, name) of the types, with their own name first, and of their members; Outer.Inner for a nested type."""
    module, owner = None, ''
    for line in signatures.splitlines():
        head = re.match(r'[^\s#][^(]*?listenreadkit\.(\w+)\.([\w.]+)', line)
        if head:
            module, owner = head.groups()
            yield module, owner, owner.split('.')[-1]
            if re.match(r'(?:\w+ )*record ', line):
                for component in re.findall(r'(?<= )(\w+)(?=, |\)$|\) )', line.partition('(')[2]):
                    yield module, owner, component
        elif line == 'resources':
            module = None
        elif line.startswith('    ') and module:
            yield module, owner, (re.match(r'.*?(\w+)\(', line) or MEMBER.search(line)).group(1)


def undescribed(signatures, text_of):
    """Members of the API which the file of their module does not name. The life cycle of an activity is Android's."""
    return [f'{module}.md: {owner}.{n}' for module, owner, n in members(signatures)
            if n not in text_of(module) and not re.match(r'on[A-Z]|attachBase', n)]


def lost_members(text, signatures):
    """`Type.member` where the type of the API has no such member and no such nested type."""
    has = {}
    for _, owner, name in members(signatures):
        *outer, own = owner.split('.')
        has.setdefault(own, set()).add(name)
        if outer:
            has.setdefault(outer[-1], set()).add(own)
    return sorted({f'{t}.{n}' for code in re.findall(r'`([^`\n]+)`', BLOCK.sub('', text))
                   for t, n in re.findall(r'\b([A-Z]\w+)\.(\w+)', code) if t in has and n not in has[t] | {'class', 'java'}})


def silent_versions(changelog):
    """The versions which do not say what an app has to do. Those before 0.8.0 have no such section."""
    found = []
    for section in re.split(r'^## ', changelog, flags=re.M)[1:]:
        number = re.match(r'(\d+)\.(\d+)\.(\d+)\b', section)
        if number and tuple(map(int, number.groups())) < (0, 8, 0):
            continue
        if not re.search(r'^### What an app has to do\n+- \S', section, re.M):
            found.append(section.split('\n')[0])
    return found


def main():
    problems = []
    signatures = (ROOT / 'docs/api/signatures.txt').read_text(encoding='utf-8')
    examples = [f.read_text(encoding='utf-8') for d in ('docs/api/examples', 'example') for f in sorted((ROOT / d).rglob('*.java'))]
    tracked = [f for d in ('core', 'text', 'anki', 'ui', 'example', 'tools', 'dicts', 'notices') for f in (ROOT / d).rglob('*')
               if f.is_file() and '__pycache__' not in f.parts]
    known = set(re.findall(r'\w+', '\n'.join([signatures, *examples, (ROOT / 'test.sh').read_text(encoding='utf-8')]
                                             + [f.read_text(encoding='utf-8', errors='replace') + str(f.relative_to(ROOT))
                                                for f in tracked if f.name != 'test_check_docs.py'])))
    for jar in sys.argv[1:]:
        with zipfile.ZipFile(jar) as platform:
            known |= {n for name in platform.namelist() for n in re.findall(r'\w+', name)}
    known |= {'docs', 'README', 'git', 'zip', 'null', 'true', 'false', 'gitignore', 'recursive', 'ACTION_OPEN_DOCUMENT'}
    documents = [ROOT / 'README.md', *sorted((ROOT / 'docs').rglob('*.md'))]
    for file in documents:
        text = file.read_text(encoding='utf-8')
        name = file.relative_to(ROOT)
        problems += [f'{name}: not in the examples: {b}' for b in loose_blocks(text, examples)]
        problems += [f'{name}: no such name: {n}' for n in unknown_names(text, known)] if len(sys.argv) > 1 else []
        problems += [f'{name}: no such member: {n}' for n in lost_members(text, signatures)]
        problems += [f'{name}: broken link: {link}' for link in broken_links(file, text)]
    words = {m: set(re.findall(r'\w+', (ROOT / f'docs/api/{m}.md').read_text(encoding='utf-8'))) for m in check_internal.MODULES}
    problems += [f'docs/api/{p} is not described' for p in undescribed(signatures, words.get)]
    problems += [f'CHANGELOG.md: "What an app has to do" is missing: {v}'
                 for v in silent_versions((ROOT / 'CHANGELOG.md').read_text(encoding='utf-8'))]
    readme = (ROOT / 'README.md').read_text(encoding='utf-8')
    section = readme.partition('\n## Public API and versions\n')[2].partition('\n## ')[0]
    listed = set(re.findall(r'`(\w+)`', section.partition('- `core`:')[2].partition('\n\n')[0]))
    problems += [f'README.md: the list of internal classes differs: {n}'
                 for n in sorted(listed ^ (set(check_internal.internal_classes()) - {'Internal'}))]
    print('\n'.join(problems) or 'Documentation: OK')
    return 1 if problems else 0


if __name__ == '__main__':
    sys.exit(main())
