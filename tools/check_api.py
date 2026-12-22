#!/usr/bin/env python3
"""Checks that every platform method, field and class the APK refers to exists in one Android API level.

    dexdump -d classes.dex | tools/check_api.py platforms/android-29/android.jar \
        --allow 'Lio/github/bsamsonov/audiobookcompanion/Compat;' --allow 'Lio/github/bsamsonov/listenreadkit/ui/Compat;'

javac does not tell this: the JDK's java.* classes are newer than the phone's (ByteBuffer.clear() returning a ByteBuffer
is a NoSuchMethodError on Android 10), and a guarded call to a newer Android method does not compile against the old
android.jar. Classes whose descriptor starts with an --allow prefix may use newer APIs: they check the version themselves.
"""

import argparse
import re
import struct
import sys
import zipfile

CLASS = re.compile(r"^\s*Class descriptor\s*:\s*'(L[^;]+;)'")
PARENT = re.compile(r"^\s*(?:Superclass\s*:|#\d+\s*:)\s*'(L[^;]+;)'")
MEMBER = re.compile(r"\b(invoke-[\w/-]+|[is](?:get|put)[\w-]*)\b.*?, \[*(L[^;]+;)\.([^:]+):(\S+) // (?:method|field)@")
NAME = re.compile(r"^\s*name\s*:\s*'([^']+)'")
SIGNATURE = re.compile(r"^\s*type\s*:\s*'([^']+)'")
DESCRIPTOR = re.compile(r'L[^;]+;')
CATCH = re.compile(r"^\s*(L[^;]+;) -> 0x[0-9a-f]+\s*$")
TYPE = re.compile(r"\b(?:new-instance|check-cast|instance-of|const-class|new-array|filled-new-array\S*)\b.*?, \[*(L[^;]+;) // type@")


def parse_class(data):
    """(parents, members) of one .class file; members are 'name:descriptor'."""
    count = struct.unpack_from('>H', data, 8)[0]
    pool, pos, i = {}, 10, 1
    while i < count:
        tag = data[pos]
        pos += 1
        if tag == 1:
            n = struct.unpack_from('>H', data, pos)[0]
            pool[i] = data[pos + 2:pos + 2 + n].decode('utf-8', 'replace')
            pos += 2 + n
        elif tag == 7:
            pool[i] = struct.unpack_from('>H', data, pos)[0]
            pos += 2
        elif tag in (8, 16, 19, 20):
            pos += 2
        elif tag == 15:
            pos += 3
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            pos += 4
        elif tag in (5, 6):
            pos += 8
            i += 1  # takes two entries
        else:
            raise ValueError(f'unknown constant pool tag {tag}')
        i += 1
    _, _, parent, n = struct.unpack_from('>HHHH', data, pos)
    pos += 8
    interfaces = struct.unpack_from(f'>{n}H', data, pos)
    pos += 2 * n
    parents = [pool[pool[c]] for c in (parent, *interfaces) if c]
    members = set()
    for _ in range(2):  # fields, then methods
        n = struct.unpack_from('>H', data, pos)[0]
        pos += 2
        for _ in range(n):
            _, name, desc, attributes = struct.unpack_from('>HHHH', data, pos)
            pos += 8
            members.add(f'{pool[name]}:{pool[desc]}')
            for _ in range(attributes):
                pos += 6 + struct.unpack_from('>I', data, pos + 2)[0]
    return parents, members


def platform(jar):
    """A lookup of the classes of android.jar: name like java/util/List -> (parents, members) or None."""
    archive = zipfile.ZipFile(jar)
    names, cache = set(archive.namelist()), {}

    def lookup(name):
        if name not in cache:
            path = name + '.class'
            cache[name] = parse_class(archive.read(path)) if path in names else None
        return cache[name]
    return lookup


def references(lines):
    """(user, class, member or None) for every reference in the code, the class headers, signatures and catches of the dex."""
    user, found = None, set()
    for line in lines:
        if m := CLASS.match(line):
            user = m.group(1)
        elif m := SIGNATURE.match(line):   # a field or parameter type that no instruction names
            found.update((user, cls, None) for cls in DESCRIPTOR.findall(m.group(1)))
        elif m := MEMBER.search(line):
            found.add((user, m.group(2), f'{m.group(3)}:{m.group(4)}'))
        elif m := (TYPE.search(line) or PARENT.match(line) or CATCH.match(line)):
            found.add((user, m.group(1), None))
    return found


def declared(lines):
    """The classes of the dex itself, in the same shape as a platform lookup: name -> (parents, members)."""
    classes, current, name = {}, None, None
    for line in lines:
        if m := CLASS.match(line):
            current = classes.setdefault(m.group(1)[1:-1], ([], set()))
        elif current is None:
            continue
        elif m := PARENT.match(line):
            current[0].append(m.group(1)[1:-1])
        elif m := NAME.match(line):
            name = m.group(1)
        elif (m := SIGNATURE.match(line)) and name:
            current[1].add(f'{name}:{m.group(1)}')
            name = None
    return classes


def has(lookup, name, member):
    """Is the member in the class or above it? Constructors are not inherited."""
    todo, seen = [name], set()
    while todo:
        name = todo.pop()
        if name in seen:
            continue
        seen.add(name)
        found = lookup(name)
        if found is None:
            continue
        parents, members = found
        if member in members:
            return True
        if not member.startswith('<init>:'):
            todo += parents + ['java/lang/Object']
    return False


def missing(lines, lookup, allow=()):
    """The references that the platform lacks, as sorted 'user -> class.member' strings."""
    lines = list(lines)
    own = declared(lines)

    def both(name):
        return own[name] if name in own else lookup(name)
    bad = set()
    for user, cls, member in references(lines):
        if user.startswith(tuple(allow)):
            continue
        name = cls[1:-1]
        if not (both(name) is not None if member is None else has(both, name, member)):
            bad.add(f'{user} -> {cls}' + (f'.{member}' if member else ''))
    return sorted(bad)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('jar', help='android.jar of the API level to check')
    ap.add_argument('--allow', action='append', default=[], help="prefix of a class that may use newer APIs")
    args = ap.parse_args()
    lines = sys.stdin.read().split('\n')
    if not any(map(CLASS.match, lines)):
        sys.exit('no classes in the input: expected the output of dexdump -d')
    bad = missing(lines, platform(args.jar), args.allow)
    if bad:
        print('\n'.join(['Not in this Android version:', *bad]), file=sys.stderr)
        sys.exit(1)


if __name__ == '__main__':
    main()
