import sqlite3
import tempfile
import unittest
from contextlib import closing
from pathlib import Path

from build_dict import build


class BuildDictTest(unittest.TestCase):
    def test_builds_sorted_senses_and_fallback_entries(self):
        with tempfile.TemporaryDirectory() as tmp:
            source = Path(tmp, "dict.sqlite3")
            output = Path(tmp, "dict.tsv")
            with closing(sqlite3.connect(source)) as db:
                db.executescript("""
                    CREATE TABLE translation (
                        lexentry TEXT, sense_num INTEGER, sense TEXT, written_rep TEXT,
                        trans_list TEXT, score INTEGER, importance INTEGER
                    );
                    CREATE TABLE simple_translation (
                        written_rep TEXT, trans_list TEXT, max_score INTEGER, rel_importance INTEGER
                    );
                """)
                db.executemany("INSERT INTO translation VALUES (?, ?, ?, ?, ?, ?, ?)", [
                    ("en__noun__fox", 1, "an animal", "Fox", "[[vulpes|fox]] | fo\u0301x | animal", 10, 1),
                    ("en__noun__fox", 1, "an animal", "Fox", "animal | creature", 8, 0),
                    ("en__verb__fox", 2, "to trick", "Fox", "to trick", 5, 0),
                    ("en__verb__cannot", 1, "not able", "Can’t", "cannot", 6, 1),
                ])
                db.executemany("INSERT INTO simple_translation VALUES (?, ?, ?, ?)", [
                    ("Fox", "unused fallback", 100, 100),
                    ("ant", "insect", 3, 2),
                ])
                db.commit()

            build(source, output)

            self.assertEqual(
                "ant\tant\t\t\tinsect\n"
                "can't\tCan’t\tverb\tnot able\tcannot\n"
                "fox\tFox\tnoun\tan animal\tfox, animal, creature\n"
                "fox\tFox\tverb\tto trick\tto trick\n",
                output.read_text(encoding="utf-8"),
            )
            self.assertFalse(output.with_name("dict.tsv.part").exists())


if __name__ == "__main__":
    unittest.main()
