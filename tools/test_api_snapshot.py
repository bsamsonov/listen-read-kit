import subprocess
import tempfile
import unittest
from pathlib import Path

TOOL = Path(__file__).with_name('ApiSnapshot.java')
SOURCE = """package kit;
import java.util.List;
@interface Internal {}
public abstract class Page<T extends Comparable<T>> implements Runnable {
    public static final int SIZE = 3;
    protected String name;
    int hidden;
    protected abstract <E extends Exception> List<? super T> read(int[] from, String... more) throws E;
    @Deprecated public void old() {}
    void secret() {}
    public record Line(int number, String text) { public Line { } public String shown() { return text; }
        public boolean equals(Line other) { return true; } public String toString() { return text; } }
    public enum Kind { B, A; public static Kind valueOf(int i) { return A; } }
    @Internal public static class Inner {}
}
"""
EXPECTED = """
public abstract class kit.Page<T extends Comparable<T>> implements Runnable
    public static final int SIZE = 3
    protected String name
    public Page()
    @Deprecated public void old()
    protected abstract <E extends Exception> java.util.List<? super T> read(int[], String...) throws E

public enum kit.Page.Kind
    B
    A
    public static kit.Page.Kind valueOf(int)

public record kit.Page.Line(int number, String text)
    public boolean equals(kit.Page.Line)
    public String shown()
"""


class ApiSnapshotTest(unittest.TestCase):
    def run_tool(self, source):
        with tempfile.TemporaryDirectory() as folder:
            file, out = Path(folder, 'Page.java'), Path(folder, 'api.txt')
            file.write_text(source)
            subprocess.run(['javac', '-d', folder, str(TOOL)], check=True)
            result = subprocess.run(['javac', '-proc:only', '-processorpath', folder, '-processor', 'ApiSnapshot', f'-Aout={out}',
                                     str(file)], capture_output=True, text=True)
            return result, out.read_text().partition('\n')[2]

    def test_signatures(self):
        result, text = self.run_tool(SOURCE)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(EXPECTED, text)

    def test_an_internal_type_in_the_api_is_an_error(self):
        result, _ = self.run_tool(SOURCE.replace('void old()', 'Inner old()').replace('old() {}', 'old() { return null; }'))
        self.assertNotEqual(0, result.returncode)
        self.assertIn('kit.Page.Inner, which is not a part of it', result.stderr)


if __name__ == '__main__':
    unittest.main()
