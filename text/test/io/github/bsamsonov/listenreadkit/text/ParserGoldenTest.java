package io.github.bsamsonov.listenreadkit.text;

import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class ParserGoldenTest {
    // The word positions and fingerprint used by the app's BookWords.
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}_]+(?:['’][\\p{L}\\p{N}_]+)*");

    public static void main(String[] args) throws Exception {
        check(BooksTest.open(BooksTest.FB2.getBytes(Charset.forName("windows-1251")), "sample.fb2"),
                List.of(0, 1, 1, 2, 2, 2, 2, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 13, 13, 14, 15),
                List.of(0, 0, 6, 0, 3, 10, 13, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 6, 0, 0),
                0x829960af482adfefL);
        check(BooksTest.open(EpubBookTest.navSample(), "sample.epub"),
                List.of(0, 0, 1, 1, 2, 3, 4),
                List.of(0, 7, 0, 5, 0, 0, 0),
                0x2843fe9cafd791cdL);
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
