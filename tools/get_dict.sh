#!/usr/bin/env bash
# Downloads the WikDict English-Russian dictionary (CC BY-SA, from Wiktionary via DBnary) to dict/en-ru.sqlite3.
set -euo pipefail
cd "$(dirname "$0")/.."
PINNED=https://download.wikdict.com/dictionaries/sqlite/2_2026-06/en-ru.sqlite3
SHA256=3f65395883b996131c9b7a7b7b7c14c1b4458c892fae0050decd71dc0a3b4b0a
URL="${DICT_URL:-$PINNED}"
mkdir -p dict
curl -fL --retry 3 -o dict/en-ru.sqlite3.part "$URL"
# The version named here is always the same file; another address (DICT_URL) may have another version.
if [ "$URL" = "$PINNED" ] && [ "$(python3 -c 'import hashlib, sys; print(hashlib.sha256(open(sys.argv[1], "rb").read()).hexdigest())' \
        dict/en-ru.sqlite3.part)" != "$SHA256" ]; then
    rm -f dict/en-ru.sqlite3.part
    echo "Wrong SHA-256: $URL" >&2
    exit 1
fi
# A mirror may answer with a web page: such a file must not stay as the dictionary.
python3 - dict/en-ru.sqlite3.part <<'PY' || { rm -f dict/en-ru.sqlite3.part; echo "not a WikDict database: $URL" >&2; exit 1; }
import sqlite3, sys
db = sqlite3.connect(sys.argv[1])
for table in ("translation", "simple_translation"):
    if not db.execute(f"SELECT 1 FROM {table} LIMIT 1").fetchone():
        sys.exit(f"{table} is empty")
PY
mv dict/en-ru.sqlite3.part dict/en-ru.sqlite3
