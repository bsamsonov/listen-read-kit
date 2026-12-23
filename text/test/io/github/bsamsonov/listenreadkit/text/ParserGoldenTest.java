package io.github.bsamsonov.listenreadkit.text;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class ParserGoldenTest {
    // The word positions and fingerprint used by the app's BookWords.
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}_]+(?:['’][\\p{L}\\p{N}_]+)*");

    private static final String HTML = """
            <!DOCTYPE html>
            <html><head><title>Sample</title><style>p { color: red }</style></head><body>
            <h1>The First Part</h1>
            <p>Plain text with <b>bold <i>and italic</i></b> words,<br>then a new line.</p>
            <h2>A <em>nested</em> heading</h2>
            <div><div><p>Deep <span>inside <strong>the <em>tags</em></strong></span></p></div></div>
            <ul><li>First item<li>Second item</ul>
            <blockquote><p>Fish &amp; chips &mdash; it&rsquo;s &#8220;quoted&#x201D;&nbsp;here</p></blockquote>
            </body></html>
            """;
    private static final String TXT_WRAPPED = """
            Chapter 1

            The first paragraph is wrapped
            over two lines.

            The second one isn't, it's alone.
            """;
    private static final String TXT_LINES = """
            Chapter 2
            Every line is a paragraph here.
              An indented one &nbsp;follows.
            Пятая строка по-русски.
            """;

    public static void main(String[] args) throws Exception {
        check(BooksTest.open(BooksTest.FB2.getBytes(Charset.forName("windows-1251")), "sample.fb2"),
                List.of(0, 1, 1, 2, 2, 2, 2, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 13, 13, 14, 15),
                List.of(0, 0, 6, 0, 3, 10, 13, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 6, 0, 0),
                0x829960af482adfefL);
        check(BooksTest.open(EpubBookTest.navSample(), "sample.epub"),
                List.of(0, 0, 1, 1, 2, 3, 4),
                List.of(0, 7, 0, 5, 0, 0, 0),
                0x2843fe9cafd791cdL);
        check(BooksTest.open(HTML.getBytes(StandardCharsets.UTF_8), "sample.html"),
                List.of(0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 4, 4, 4, 4, 5, 5, 6, 6, 7, 7, 7, 7, 7),
                List.of(0, 4, 10, 0, 6, 11, 16, 21, 25, 32, 0, 5, 7, 11, 0, 2, 9, 0, 5, 12, 16, 0, 6, 0, 7, 0, 7, 15, 21, 29),
                0x44f83076d55c5de4L);
        check(BooksTest.open(TXT_WRAPPED.getBytes(StandardCharsets.UTF_8), "wrapped.txt"),
                List.of(0, 0, 1, 1, 1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 2, 2),
                List.of(0, 8, 0, 4, 10, 20, 23, 31, 36, 40, 0, 4, 11, 15, 22, 27),
                0xa578993470aa453fL);
        check(BooksTest.open(TXT_LINES.getBytes(StandardCharsets.UTF_8), "lines.txt"),
                List.of(0, 0, 1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3),
                List.of(0, 8, 0, 6, 11, 14, 16, 26, 0, 3, 12, 16, 0, 6, 13, 16),
                0x54d13c5215d05373L);
        System.out.println("ParserGoldenTest: OK");
    }

    private static void check(Book book, List<Integer> blocks, List<Integer> offsets, long fingerprint) {
        List<Integer> actualBlocks = new ArrayList<>(), actualOffsets = new ArrayList<>();
        long actualFingerprint = 0;
        for (int block = 0; block < book.blocks.size(); block++) {
            var words = WORD.matcher(book.blocks.get(block).text);
            while (words.find()) {
                actualBlocks.add(block);
                actualOffsets.add(words.start());
                actualFingerprint = actualFingerprint * 1_000_003 + words.group().toLowerCase(Locale.ROOT).replace('’', '\'').hashCode();
            }
        }
        eq(blocks, actualBlocks);
        eq(offsets, actualOffsets);
        eq(fingerprint, actualFingerprint);
    }
}
