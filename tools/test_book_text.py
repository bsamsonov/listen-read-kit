import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().with_name('book_text.sh')


@unittest.skipUnless(shutil.which('javac'), 'needs javac')
class BookTextTest(unittest.TestCase):
    def test_from_another_directory_only_the_tsv_is_on_stdout(self):
        classes = SCRIPT.parent.parent / 'build' / 'cli'
        shutil.rmtree(classes, ignore_errors=True)   # so that this run compiles
        with tempfile.TemporaryDirectory() as tmp:
            Path(tmp, 'My book.txt').write_text('First \\ line.\n\nSecond.\n', encoding='utf-8')
            for _ in range(2):
                out = subprocess.run(['bash', str(SCRIPT), 'My book.txt'], cwd=tmp, check=True,
                                     stdout=subprocess.PIPE).stdout
                self.assertEqual('#My book\t\ten\n0\t0\tFirst \\\\ line.\n1\t0\tSecond.\n', out.decode('utf-8'))


if __name__ == '__main__':
    unittest.main()
