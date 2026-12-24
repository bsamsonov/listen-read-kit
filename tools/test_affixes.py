"""Every affix of WordParts has its explanation in both languages of the interface."""
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent.parent


class AffixesTest(unittest.TestCase):
    def test_every_affix_is_explained(self):
        source = (ROOT / "core/src/io/github/bsamsonov/listenreadkit/core/WordParts.java").read_text(encoding="utf-8")
        listed = re.search(r"AFFIXES = List\.of\((.*?)\);", source, re.S).group(1)
        affixes = [a.strip() for a in listed.split(",")]
        self.assertGreater(len(affixes), 20)
        for folder in ("values", "values-ru"):
            items = ET.parse(ROOT / "ui/res" / folder / "strings.xml").findall("string-array[@name='kit_affixes']/item")
            self.assertEqual(len(affixes), len(items), folder)
            self.assertTrue(all((i.text or "").strip() for i in items), folder)


if __name__ == "__main__":
    unittest.main()
