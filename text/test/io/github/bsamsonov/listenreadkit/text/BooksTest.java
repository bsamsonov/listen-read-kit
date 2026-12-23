package io.github.bsamsonov.listenreadkit.text;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

final class BooksTest {
    static final String FB2 = """
            <?xml version='1.0' encoding=windows-1251?>
            <fb:FictionBook xmlns:fb="test" xmlns:l="links">
              <description>
                <title-info>
                  <book-title>Тихий &amp; громкий</book-title>
                  <author><last-name>Иванов</last-name><first-name>Иван</first-name>
                      <middle-name>И.</middle-name></author>
                  <author><last-name>Петрова</last-name><first-name>Анна</first-name></author>
                  <annotation><p>Аннотация вне книги</p></annotation><lang>RU-ru</lang>
                  <translator><first-name>Не автор</first-name></translator>
                </title-info>
                <document-info><author><first-name>Редактор</first-name></author></document-info>
              </description>
              <body><title><p>Книга</p></title><section><title><p>Часть</p><p>первая</p></title>
                <p> До&nbsp;<strong>жи<emphasis>р</emphasis>но</strong>  <a l:href='#n' type=note>[1]</a>  &shy;после.</p>
                <empty-line/><empty-line/><p>&nbsp; &shy;</p><empty-line />
                <epigraph><p>Начало</p><text-author>Автор</text-author></epigraph>
                <cite><p>Цитата</p><text-author>Другой</text-author></cite>
                <poem><stanza><v>Строка</v><v><emphasis>Вторая</emphasis></v></stanza>
                    <text-author>Поэт</text-author></poem>
                <section><title><p>Глава</p></title><subtitle>Подзаголовок</subtitle>
                  <table><tr><td><p>Раз</p><p>и ещё</p></td><td><strong>Два</strong></td></tr></table>
                  <image l:href="#img"/>
                </section>
              </section></body>
              <body name=notes><section id=n><p><![CDATA[</body>]]>NO NOTES</p></section></body>
              <body name='comments'><p>NO COMMENTS</p></body>
              <body name='appendix'><p>Конец</p></body>
              <binary id='img'>BASE64<not-markup></binary>
            </fb:FictionBook>
            """;

    public static void main(String[] args) {
        try {
            fb2();
            txt();
            markedTxt();
            binary();
            noise();
            loneHtml();
            language();
            html();
            System.out.println("BooksTest: ok");
        } catch (Exception | AssertionError error) {
            error.printStackTrace();
            System.exit(1);
        }
    }

    private static void fb2() throws IOException {
        byte[] encoded = FB2.getBytes(Charset.forName("windows-1251"));
        Book book = open(encoded, "actually.txt");
        eq("Тихий & громкий", book.title);
        eq("Иван И. Иванов, Анна Петрова", book.author);
        eq("ru", book.lang);
        eq(List.of("Книга", "Часть первая", "До жирно [1] после.", "", "Начало", "Автор",
                "Цитата", "Другой", "Строка", "Вторая", "Поэт", "Глава", "Подзаголовок",
                "Раз и ещё", "Два", "Конец"), texts(book));
        eq(List.of(Block.HEADING, Block.HEADING, Block.PARAGRAPH, Block.EMPTY, Block.EPIGRAPH,
                Block.EPIGRAPH, Block.CITE, Block.CITE, Block.POEM, Block.POEM, Block.POEM,
                Block.HEADING, Block.SUBTITLE, Block.PARAGRAPH, Block.PARAGRAPH, Block.PARAGRAPH),
                book.blocks.stream().map(block -> block.kind).toList());
        eq(1, book.blocks.get(0).level);
        eq(0, book.blocks.get(2).level);
        eq(2, book.blocks.get(11).level);
        styles(book.blocks.get(2), 3, 5, Block.BOLD, 5, 6, Block.BOLD | Block.ITALIC, 6, 8, Block.BOLD);
        styles(book.blocks.get(9), 0, 6, Block.ITALIC);
        styles(book.blocks.get(14), 0, 3, Block.BOLD);
        book.blocks.get(14).styles()[0] = 1;
        eq("[0, 3, 1]", Arrays.toString(book.blocks.get(14).styles()));
        eq("[]", Arrays.toString(new Block(Block.PARAGRAPH, 0, "", null).styles()));
        eq(List.of("1:1:Часть первая", "2:11:Глава"), toc(book));

        byte[] archive = zip("readme.txt", "ignore", "deep/BOOK.FB2",
                FB2.replace("windows-1251", "UTF-8"), "another.fb2", "<FictionBook/>");
        Book zipped = open(archive, "archive.fb2.zip");
        eq(texts(book), texts(zipped));
        eq(toc(book), toc(zipped));
        meta(zipped, Books.metadata(new ByteArrayInputStream(archive), "book.zip"));

        byte[] utf16 = ("\uFEFF<FictionBook><body><p>Текст</p></body></FictionBook>")
                .getBytes(StandardCharsets.UTF_16LE);
        Book guessed = open(utf16, "book.fb2");
        eq(List.of("Текст"), texts(guessed));
        eq("ru", guessed.lang);
        meta(guessed, Books.metadata(new ByteArrayInputStream(utf16), "book.fb2"));

        byte[] longFb2 = ("<FictionBook><description><title-info><lang>en</lang></title-info>"
                + "</description><body><p>" + "a".repeat(100_000) + "</p></body></FictionBook>")
                .getBytes(StandardCharsets.UTF_8);
        ByteArrayInputStream guard = new ByteArrayInputStream(longFb2) {
            @Override
            public synchronized int read(byte[] bytes, int off, int len) {
                if (pos >= 32_768) throw new AssertionError("FB2 metadata consumed the body");
                return super.read(bytes, off, len);
            }
        };
        eq(new Books.Metadata("", ""), Books.metadata(guard, "book.fb2"));
    }

    private static void txt() throws IOException {
        for (String name : List.of("x.FB2", "x.Fb2.ZiP", "x.ZIP", "x.EPUB", "x.TXT", "x.HTM", "x.HTML"))
            eq(true, Books.supported(name));
        eq(false, Books.supported("a.bin"));
        eq(false, Books.supported(null));
        Book txt = open("plain&nbsp;text\r\nnext\r\n".getBytes(StandardCharsets.UTF_8), "folder/read.txt");
        eq(List.of("plain text", "next"), texts(txt));
        eq("read", txt.title);
        eq("en", txt.lang);
        eq(List.of(), txt.toc);
        byte[] encoded = "\nПервая строка\n  вторая\u00a0строка\n\n\nДру\u00adгой абзац\n"
                .getBytes(Charset.forName("windows-1251"));
        Book russian = open(encoded, "Книга.TXT");
        eq("ru", russian.lang);
        eq("Книга", russian.title);
        eq(List.of("Первая строка вторая строка", "Другой абзац"), texts(russian));
        meta(russian, Books.metadata(new ByteArrayInputStream(encoded), "Книга.TXT"));
        Book bom = open("\uFEFFЯ\nБ".getBytes(StandardCharsets.UTF_8), "x.txt");
        eq(List.of("Я", "Б"), texts(bom));
    }

    private static void markedTxt() throws IOException {
        String input = "\uFEFFПервая строка\r\nSecond line\r\n";
        for (String charset : List.of("UTF-16LE", "UTF-16BE", "UTF-32LE", "UTF-32BE")) {
            byte[] bytes = input.getBytes(Charset.forName(charset));
            Book book = open(bytes, "marked.txt");
            eq(List.of("Первая строка", "Second line"), texts(book));
            meta(book, Books.metadata(new ByteArrayInputStream(bytes), "marked.txt"));
            // A cut off last character is replaced, it does not break the book.
            Book cut = open(Arrays.copyOf(bytes, bytes.length - 1), "cut.txt");
            eq("Первая строка", texts(cut).get(0));
        }
        // Some broken characters do not make a UTF-8 text a windows-1251 one.
        byte[] broken = "Первая “строка” ?".getBytes(StandardCharsets.UTF_8);
        broken[broken.length - 1] = (byte) 0x93;
        eq(List.of("Первая “строка” \ufffd"), texts(open(broken, "x.txt")));
        byte[] cut = "\uFEFFCafé ?".getBytes(StandardCharsets.UTF_8);
        cut[cut.length - 1] = (byte) 0x93;   // the mark names the encoding however many are broken
        eq(List.of("Café \ufffd"), texts(open(cut, "x.txt")));
    }

    private static void binary() throws IOException {
        for (byte[] bytes : List.of("<\0a\0".getBytes(StandardCharsets.US_ASCII), "Text".getBytes(StandardCharsets.UTF_16LE),
                "%PDF-1.7\n1 0 obj".getBytes(StandardCharsets.US_ASCII),
                "%PDF-1.7\n(<html>)".getBytes(StandardCharsets.US_ASCII), new byte[5000])) {
            for (boolean meta : new boolean[]{false, true}) {
                try {
                    if (meta) Books.metadata(new ByteArrayInputStream(bytes), "x.txt");
                    else open(bytes, "x.txt");
                } catch (IOException expected) {
                    continue;
                }
                throw new AssertionError("A binary file is read as a book");
            }
        }
        // One stray zero in a long text
        String stray = "word ".repeat(100) + "\0";
        eq(List.of(stray), texts(open(stray.getBytes(StandardCharsets.US_ASCII), "x.txt")));
        eq(List.of("About %PDF-1.7"), texts(open("About %PDF-1.7".getBytes(StandardCharsets.US_ASCII), "x.txt")));
        eq(List.of(), texts(open(new byte[0], "x.txt")));
    }

    /** A damaged EPUB may be left without the mark of a ZIP and with few zero bytes. */
    private static void noise() throws IOException {
        for (int seed = 0; seed < 20; seed++) {
            for (int size : new int[]{300, 50_000}) {
                byte[] bytes = new byte[size];
                new java.util.Random(seed).nextBytes(bytes);
                for (String name : List.of("book.epub", "book.fb2.zip", "book.txt")) {
                    try {
                        open(bytes, name);
                    } catch (IOException expected) {
                        continue;
                    }
                    throw new AssertionError("Noise is read as a book: " + name + ", seed " + seed + ", size " + size);
                }
            }
        }
        // Page breaks and a few control characters are met in old plain texts
        String old = "A line of an old text.\r\n\f\tAnother line.\u001A ".repeat(20);
        if (texts(open(old.getBytes(StandardCharsets.US_ASCII), "x.txt")).isEmpty()) throw new AssertionError("An old text is refused");
        // Short lines which end with a vertical tab
        eq("Short verse", texts(open("Short verse\u000B".repeat(100).getBytes(StandardCharsets.US_ASCII), "x.txt")).get(0));
        // Something like a tag is met in noise by chance
        for (int seed = 0; seed < 20; seed++) {
            byte[] bytes = new byte[4096];
            new java.util.Random(seed).nextBytes(bytes);
            System.arraycopy("<b>".getBytes(StandardCharsets.US_ASCII), 0, bytes, 100, 3);
            try {
                open(bytes, "book.html");
            } catch (IOException expected) {
                continue;
            }
            throw new AssertionError("Noise is read as a web page, seed " + seed);
        }
    }

    private static void loneHtml() throws IOException {
        // The html tag may be left out
        String body = "<title>T</title><body><h1>One</h1><p>Text <i>and</i> more";
        for (String start : List.of("<!DOCTYPE html>", "\n<!-- saved -->\n<!doctype HTML>\n")) {
            Book book = open((start + body).getBytes(StandardCharsets.UTF_8), "x.txt");
            eq("T", book.title);
            eq(List.of("One", "Text and more"), texts(book));
        }
        eq(List.of("One", "Text and more"), texts(open(body.getBytes(StandardCharsets.UTF_8), "x.HTM")));
        eq(List.of("a < b", "c > d"), texts(open("a < b\nc > d".getBytes(StandardCharsets.UTF_8), "x.html")));
        eq(List.of("Begin with <!DOCTYPE html>."), texts(open("Begin with <!DOCTYPE html>.".getBytes(StandardCharsets.UTF_8), "x.txt")));

        // No encoding is named
        String russian = "<html><title>Тест</title><p>Да, “нет”";
        for (String charset : List.of("windows-1251", "UTF-8")) {
            byte[] bytes = russian.getBytes(Charset.forName(charset));
            Book book = open(bytes, "x.html");
            eq("Тест", book.title);
            eq("ru", book.lang);
            eq(List.of("Да, “нет”"), texts(book));
            meta(book, Books.metadata(new ByteArrayInputStream(bytes), "x.html"));
        }

        // The metadata are read from the first megabyte, which may end inside a letter
        String start = "<html><title>Caf\u00e9</title><p>";
        int length = start.getBytes(StandardCharsets.UTF_8).length;
        byte[] cut = (start + "a".repeat((1 << 20) - 1 - length) + "\u00e9").getBytes(StandardCharsets.UTF_8);
        eq("Caf\u00e9", Books.metadata(new ByteArrayInputStream(cut), "x.html").title());
    }

    private static void language() throws IOException {
        // A Russian note and one look-alike letter (U+0441) in an English book; English words in a Russian one.
        String english = "The quick brown fox jumps over the lazy dog, \u0441arefully.";
        String note = "Примечание.";
        String russian = "Он открыл файл README и прочитал его до конца.";
        String words = "Unit test, API.";
        for (String[] sample : new String[][] {
                {english, note, "en"}, {note, english, "en"}, {russian, words, "ru"}, {words, russian, "ru"},
                {"1 2 3", "...", "en"}, {"ab", "вг", "en"}}) {
            String first = sample[0], second = sample[1], lang = sample[2];
            eq(lang, open((first + "\n" + second).getBytes(StandardCharsets.UTF_8), "x.txt").lang);
            eq(lang, open(("<html><body><p>" + first + "</p><p>" + second + "</p></body></html>")
                    .getBytes(StandardCharsets.UTF_8), "x.html").lang);
            eq(lang, open(("<FictionBook><body><p>" + first + "</p><p>" + second + "</p></body></FictionBook>")
                    .getBytes(StandardCharsets.UTF_8), "x.fb2").lang);
            eq(lang, open(epub("", first, second), "x.epub").lang);
        }
        // A declared language stands, wherever it is declared.
        eq("de", open(epub("<dc:language>de</dc:language>", russian, russian), "x.epub").lang);
        eq("de", open(("<html lang=de><body><p>" + russian + "</p></body></html>")
                .getBytes(StandardCharsets.UTF_8), "x.html").lang);
        eq("de", open(("<FictionBook><body><p>" + russian + "</p></body><description><title-info><lang>de</lang>"
                + "</title-info></description></FictionBook>").getBytes(StandardCharsets.UTF_8), "x.fb2").lang);
        // Metadata is also found after the body.
        byte[] late = "<FictionBook><body><p>Text</p></body><description><title-info><book-title>Late</book-title></title-info></description></FictionBook>"
                .getBytes(StandardCharsets.UTF_8);
        eq("Late", Books.metadata(new ByteArrayInputStream(late), "x.fb2").title());
    }

    private static byte[] epub(String declared, String first, String second) throws IOException {
        return zip("META-INF/container.xml", "<container><rootfiles><rootfile full-path='book.opf'/></rootfiles></container>",
                "book.opf", "<package><metadata>" + declared + "</metadata><manifest><item id='a' href='a.html'/>"
                        + "<item id='b' href='b.html'/></manifest><spine><itemref idref='a'/><itemref idref='b'/>"
                        + "</spine></package>",
                "a.html", "<html><body><p>" + first + "</p></body></html>",
                "b.html", "<html><body><p>" + second + "</p></body></html>");
    }

    private static void html() throws IOException {
        String input = """
                <?ignore something?>
                <!DOCTYPE html [ <!ENTITY dummy "dummy > value"> ]>
                <HTML XML:lang='EN-gb'><head><title> A&nbsp; title &copy; </title>
                <style>.a { content: '<p>bad'; }</style></head>
                <body><!-- <p>comment</p> --><h2 ID=first>Introduction</h2>
                <div>lead<p><b>A<b>B</b><i>&#x1F600;</i> C</b><br>Next<p>New
                <blockquote>Quote<br><p><em>Inside</em></p></blockquote>
                <ul><li>One<li>Two</ul>
                <p>Entities &mdash;&ndash;&hellip; &laquo;&raquo; &ldquo;&rdquo;&lsquo;&rsquo;
                 &lt;&gt;&apos;&quot; &#169; &unknown; <![CDATA[<hi> &amp; x]]]> < 5</p>
                <script>if (x < y) document.write('<p>script</p>');</script>
                <svg><svg><text>hide</text></svg><text>hide too</text></svg><img src=test.png>
                <p>Unclosed <em>tail
                """;
        byte[] bytes = ("\uFEFF" + input).getBytes(StandardCharsets.UTF_8);
        Book html = open(bytes, "not-html.fb2");
        eq("A title ©", html.title);
        eq("en", html.lang);
        eq(List.of("Introduction", "lead", "AB😀 C", "Next", "New", "Quote", "Inside", "One", "Two",
                "Entities —–… «» “”‘’ <>'\" © &unknown; <hi> &amp; x] < 5", "Unclosed tail"), texts(html));
        eq(List.of("2:0:Introduction"), toc(html));
        // The ends of both tables, a word with an accent, a name in the wrong case
        eq("C\u00f3rdoba \u00a0\u00a1\u00d6\u00ff \u0152\u03a9\u03c9\u2020\u2666' &OACUTE; &oacute", Markup.entities(
                "C&oacute;rdoba &nbsp;&iexcl;&Ouml;&yuml; &OElig;&Omega;&omega;&dagger;&diams;&apos; &OACUTE; &oacute"));
        eq(Block.CITE, html.blocks.get(5).kind);
        eq(Block.CITE, html.blocks.get(6).kind);
        styles(html.blocks.get(2), 0, 2, Block.BOLD, 2, 4, Block.BOLD | Block.ITALIC, 4, 6, Block.BOLD);
        styles(html.blocks.get(10), 9, 13, Block.ITALIC);
        meta(html, Books.metadata(new ByteArrayInputStream(bytes), "test.html"));

        byte[] encoded = "<html><head><meta charset=windows-1251><title>Тест</title></head><p>Да</p>"
                .getBytes(Charset.forName("windows-1251"));
        Book other = open(encoded, "test.htm");
        eq("Тест", other.title);
        eq("ru", other.lang);
        eq(List.of("Да"), texts(other));
        meta(other, Books.metadata(new ByteArrayInputStream(encoded), "test.htm"));
    }

    static void styles(Block block, int... expected) {
        eq(Arrays.toString(expected), Arrays.toString(block.styles));
    }

    static Book open(byte[] bytes, String name) throws IOException {
        return Books.open(new ByteArrayInputStream(bytes), name);
    }

    static byte[] zip(String... entries) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (int i = 0; i < entries.length; i += 2) {
                zip.putNextEntry(new ZipEntry(entries[i]));
                zip.write(entries[i + 1].getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    static List<String> texts(Book book) {
        return book.blocks.stream().map(block -> block.text).toList();
    }

    static List<String> toc(Book book) {
        return book.toc.stream().map(entry -> entry.level + ":" + entry.block + ":" + entry.title).toList();
    }

    static void meta(Book expected, Books.Metadata meta) {
        eq(expected.title, meta.title());
        eq(expected.author, meta.author());
    }
}
