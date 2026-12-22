#!/usr/bin/env bash
# book_text.sh <book>: the book as TSV on stdout (the format is described in BookText), compiled when needed.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CLASSES="$ROOT/build/cli"
SOURCES=("$ROOT/core/src" "$ROOT/text/src" "$ROOT/text/cli")

compile() {
    if [ -f "$CLASSES/.built" ] && [ -z "$(find "${SOURCES[@]}" -name '*.java' -newer "$CLASSES/.built" -print -quit)" ]; then return; fi
    rm -rf "$CLASSES" && mkdir -p "$CLASSES"
    touch "$CLASSES/.building"   # a source changed during the compilation is newer than this
    find "${SOURCES[@]}" -name '*.java' -print0 | xargs -0 javac --release 17 -encoding UTF-8 -d "$CLASSES" 1>&2
    mv "$CLASSES/.building" "$CLASSES/.built"
}

mkdir -p "$ROOT/build"
{
    ! command -v flock > /dev/null || flock 9   # two books at once: one compiles, the other waits
    compile
} 9> "$ROOT/build/cli.lock"
exec java -cp "$CLASSES" io.github.bsamsonov.listenreadkit.text.BookText "$@"
