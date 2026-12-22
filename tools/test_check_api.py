import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

import check_api

DUMP = """
  Class descriptor  : 'Lapp/Screen;'
  Superclass        : 'Landroid/Activity;'
  Interfaces        -
    #0              : (in Lapp/Screen;)
      name          : 'mine'
      type          : '()V'
000: |0000: invoke-virtual {v0}, Lapp/Screen;.finish:()V // method@0001
000: |0000: invoke-virtual {v0}, Lapp/Screen;.mine:()V // method@0006
000: |0001: invoke-virtual {v0}, Ljava/Buffer;.clear:()Ljava/ByteBuffer; // method@0002
000: |0002: invoke-virtual {v0}, Ljava/ByteBuffer;.clear:()Ljava/Buffer; // method@0003
000: |0003: sget-object v0, Ljava/Charsets;.UTF_8:Ljava/Charset; // field@0004
  Class descriptor  : 'Lapp/Compat;'
  Superclass        : 'Ljava/Object;'
000: |0000: invoke-virtual {v0}, Landroid/Window;.controller:()V // method@0005
""".split('\n')

PLATFORM = {
    'android/Activity': ([], {'finish:()V'}),
    'java/Object': ([], set()),
    'java/Buffer': ([], {'clear:()Ljava/Buffer;'}),
    'java/ByteBuffer': (['java/Buffer'], set()),
    'java/Charsets': ([], {'UTF_8:Ljava/Charset;'}),
    'android/Window': ([], set()),
}


class MissingTest(unittest.TestCase):
    def test_reports_what_the_platform_lacks(self):
        self.assertEqual(['Lapp/Compat; -> Landroid/Window;.controller:()V',
                          'Lapp/Screen; -> Ljava/Buffer;.clear:()Ljava/ByteBuffer;'],
                         check_api.missing(DUMP, PLATFORM.get))

    def test_allowed_class_may_use_newer_apis(self):
        self.assertEqual(['Lapp/Screen; -> Ljava/Buffer;.clear:()Ljava/ByteBuffer;'],
                         check_api.missing(DUMP, PLATFORM.get, ['Lapp/Compat']))

    def test_checks_library_classes_with_only_compat_allowed(self):
        library = [
            "  Class descriptor  : 'Lio/github/bsamsonov/listenreadkit/ui/Compat;'",
            "000: |0000: invoke-virtual {v0}, Landroid/Window;.controller:()V // method@0005",
            "  Class descriptor  : 'Lio/github/bsamsonov/listenreadkit/ui/CompatHelper;'",
            "000: |0000: invoke-virtual {v0}, Landroid/Window;.controller:()V // method@0005",
            "  Class descriptor  : 'Lio/github/bsamsonov/listenreadkit/ui/WordCard;'",
            "000: |0000: invoke-virtual {v0}, Landroid/Window;.controller:()V // method@0005",
        ]
        self.assertEqual(['Lapp/Screen; -> Ljava/Buffer;.clear:()Ljava/ByteBuffer;',
                          'Lio/github/bsamsonov/listenreadkit/ui/CompatHelper; -> Landroid/Window;.controller:()V',
                          'Lio/github/bsamsonov/listenreadkit/ui/WordCard; -> Landroid/Window;.controller:()V'],
                         check_api.missing(DUMP + library, PLATFORM.get,
                                           ['Lapp/Compat;', 'Lio/github/bsamsonov/listenreadkit/ui/Compat;']))

    def test_reports_types_named_only_in_signatures_and_catches(self):
        dump = ["  Class descriptor  : 'Lapp/Screen;'", "      name          : 'format'",
                "      type          : '[Ljava/HexFormat;'", "      name          : 'show'",
                "      type          : '(Ljava/Object;)Landroid/Gone;'", "          Ljava/XmlError; -> 0x0006"]
        self.assertEqual(['Lapp/Screen; -> Landroid/Gone;', 'Lapp/Screen; -> Ljava/HexFormat;', 'Lapp/Screen; -> Ljava/XmlError;'],
                         check_api.missing(dump, PLATFORM.get))


@unittest.skipUnless(shutil.which('javac'), 'needs javac')
class ParseClassTest(unittest.TestCase):
    def test_parents_and_members(self):
        with tempfile.TemporaryDirectory() as tmp:
            source = Path(tmp, 'A.java')
            source.write_text('class A extends Thread implements Comparable<A> { long big = 1L << 40; double d = 2.5;\n'
                              '  public int compareTo(A a) { return 0; } }')
            subprocess.run(['javac', '-d', tmp, str(source)], check=True)
            parents, members = check_api.parse_class(Path(tmp, 'A.class').read_bytes())
        self.assertEqual(['java/lang/Thread', 'java/lang/Comparable'], parents)
        self.assertLessEqual({'big:J', 'd:D', 'compareTo:(LA;)I', '<init>:()V'}, members)


if __name__ == '__main__':
    unittest.main()
