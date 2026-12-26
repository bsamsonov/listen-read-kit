package io.github.bsamsonov.listenreadkit.text;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;
import static io.github.bsamsonov.listenreadkit.text.BooksTest.texts;
import static io.github.bsamsonov.listenreadkit.text.BooksTest.zip;
import static java.nio.charset.StandardCharsets.UTF_8;

/** The beginning of a book: the same title, authors, language and first blocks as of the whole book, and no more of it. */
final class BeginningTest {
    private static final String FB2 = "<FictionBook><description><title-info><author><first-name>Jane</first-name><last-name>Austen</last-name></author>"
            + "<book-title>Emma</book-title>%s</title-info></description><body><section><title><p>One</p></title>"
            + "<p>First words.</p><p>Second words.</p></section><section><title><p>Two</p></title><p>Third words.</p></section></body></FictionBook>";

    public static void main(String[] args) throws Exception {
        byte[] fb2 = String.format(FB2, "<lang>en</lang>").getBytes(UTF_8);
        same(fb2, "emma.fb2", 15, List.of("One", "First words."));
        same(fb2, "emma.fb2", 1, List.of("One"));
        same(fb2, "emma.fb2", 16, List.of("One", "First words.", "Second words."));
        same(zip("emma.fb2", new String(fb2, UTF_8)), "emma.fb2.zip", 15, List.of("One", "First words."));
        // No language is named: the letters of the beginning tell it
        Book russian = beginning(String.format(FB2, "").replace("First words.", "\u041f\u0435\u0440\u0432\u044b\u0435 \u0441\u043b\u043e\u0432\u0430.").getBytes(UTF_8), "emma.fb2", 15);
        eq("ru", russian.lang);

        byte[] epub = epub("<p>Third words.</p>");
        same(epub, "emma.epub", 15, List.of("One", "First words."));
        same(epub, "emma.epub", 16, List.of("One", "First words.", "Second words."));
        same(epub, "emma.epub", 29, List.of("One", "First words.", "Second words.", "Third words."));
        same("<html lang='en'><head><title>Emma</title></head><body><p>First words.</p><p>Second words.</p></body></html>".getBytes(UTF_8),
                "emma.html", 5, List.of("First words."));
        eq(List.of("First words.", "Second words."), texts(beginning("First words.\n\nSecond words.".getBytes(UTF_8), "emma.txt", 5)));

        // Ends with a whole block, whatever tags are inside it; the space between the tags is not text
        for (String[] styled : new String[][]{{"<html lang='en'>\n   <head><title>Emma</title></head>\n   <body>\n   <p>First <em>words</em>.</p><p>Second</p></body></html>", "emma.html"},
                {String.format(FB2, "<lang>en</lang>").replace("<body>", "<body>\n     ").replace("<title><p>One</p></title>", "\n     ")
                        .replace("First words", "First <emphasis>words</emphasis>"), "emma.fb2"}}) {
            for (int characters : new int[]{1, 3, 8, 12}) same(styled[0].getBytes(UTF_8), styled[1], characters, List.of("First words."));
        }
        same(String.format(FB2, "<lang>en</lang>").replace("<title><p>One</p></title>", "First words.<empty-line/>").getBytes(UTF_8),
                "emma.fb2", 12, List.of("First words."));
        // However much is asked for, the contents are not looked at
        byte[] badContents = zip(
                "META-INF/container.xml", "<container><rootfiles><rootfile full-path='book.opf'/></rootfiles></container>",
                "book.opf", "<package><metadata><title>Emma</title><language>en</language></metadata><manifest><item id='1' href='1.xhtml'/>"
                        + "<item id='n' href='nav.xhtml' properties='nav'/></manifest><spine><itemref idref='1'/></spine></package>",
                "1.xhtml", "<html><body><p>First words.</p></body></html>",
                "nav.xhtml", "<?xml version='1.0' encoding='no-such'?><html><body><nav><ol><li><a href='1.xhtml'>One</a></li></ol></nav></body></html>");
        for (int characters : new int[]{1000, Integer.MAX_VALUE}) eq(List.of("First words."), texts(beginning(badContents, "emma.epub", characters)));

        // The rest of the file is not read
        int[] read = {0};
        byte[] big = new String(fb2, UTF_8).replace("Third words.", "word ".repeat(1_000_000)).getBytes(UTF_8);
        eq("Emma", Books.beginning(new ByteArrayInputStream(big) {
            @Override public int read(byte[] to, int at, int length) {
                int n = super.read(to, at, Math.min(length, 4096));
                read[0] += Math.max(0, n);
                return n;
            }
        }, "emma.fb2", 15).title);
        eq(true, read[0] < 100_000);

        // The caller closes the stream
        boolean[] closed = {false};
        InputStream in = new ByteArrayInputStream(fb2) { @Override public void close() { closed[0] = true; } };
        Books.beginning(in, "emma.fb2", 15);
        eq(false, closed[0]);
        try {
            Books.beginning(in, "emma.fb2", 0);
            throw new AssertionError("no characters");
        } catch (IllegalArgumentException expected) {}
        try {
            beginning(new byte[]{'%', 'P', 'D', 'F', '-', '1'}, "emma.fb2", 15);
            throw new AssertionError("not a book");
        } catch (IOException expected) {}
        System.out.println("BeginningTest: ok");
    }

    private static Book beginning(byte[] bytes, String name, int characters) throws IOException {
        return Books.beginning(new ByteArrayInputStream(bytes), name, characters);
    }

    private static void same(byte[] bytes, String name, int characters, List<String> blocks) throws IOException {
        Book all = Books.open(new ByteArrayInputStream(bytes), name), start = beginning(bytes, name, characters);
        eq(blocks, texts(start));
        for (int i = 0; i < blocks.size(); i++) eq(all.blocks.get(i).kind, start.blocks.get(i).kind);
        eq(List.of(all.title, all.author, all.lang), List.of(start.title, start.author, start.lang));
        eq(0, start.toc.size());
    }

    private static byte[] epub(String second) throws IOException {
        return zip(
                "META-INF/container.xml", "<container><rootfiles><rootfile full-path='book.opf'/></rootfiles></container>",
                "book.opf", "<package><metadata><title>Emma</title><creator>Jane Austen</creator><language>en</language></metadata>"
                        + "<manifest><item id='c' href='c.xhtml'/><item id='1' href='1.xhtml'/><item id='2' href='2.xhtml'/></manifest>"
                        + "<spine><itemref idref='c'/><itemref idref='1'/><itemref idref='2'/></spine></package>",
                "c.xhtml", "<html><body><img src='cover.jpg'/></body></html>",
                "1.xhtml", "<html><body><h1>One</h1><p>First words.</p><p>Second words.</p></body></html>",
                "2.xhtml", "<html><body>" + second + "</body></html>");
    }
}
