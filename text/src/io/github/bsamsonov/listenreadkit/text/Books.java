package io.github.bsamsonov.listenreadkit.text;

import io.github.bsamsonov.listenreadkit.core.Whitespace;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

public final class Books {
    enum Format { FB2, FB2_ZIP, EPUB, HTML, TXT }

    private static final int PREFIX_SIZE = 4096;
    /** The title of an HTML book is looked for in so many bytes when its encoding has to be found out first. */
    private static final int HEAD_SIZE = 1 << 20;
    private static final String TAG_PREFIX = "<(?:[\\w.-]+:)?";
    private static final Pattern FB2 = Pattern.compile(TAG_PREFIX + "FictionBook(?=[\\s/>])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML = Pattern.compile(TAG_PREFIX + "html(?=[\\s/>])",
            Pattern.CASE_INSENSITIVE);
    /** HTML 5 lets a document leave out the html tag, but not this. */
    private static final Pattern HTML_DOCTYPE = Pattern.compile("^\\s*(?:<!--.*?-->\\s*)*<!DOCTYPE\\s+html\\b",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern TAG = Pattern.compile("</?[a-zA-Z][^<>]*>");
    private static final Pattern XML_ENCODING = Pattern.compile(
            "<\\?xml\\s+[^?>]*?\\bencoding\\s*=\\s*['\"]?([\\w.:-]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_ENCODING = Pattern.compile(
            "<meta\\b[^>]*?\\bcharset\\s*=\\s*['\"]?([\\w.:-]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern COMMENT = Pattern.compile("<!--.*?(?:-->|\\z)", Pattern.DOTALL);
    private static final Pattern LANGUAGE = Pattern.compile("^[a-zA-Z]{2,8}(?=$|[-_])");
    private static final Pattern CHAPTER_LABEL = Pattern.compile(
            "L|(?:XL|X{0,3})(?:IX|IV|V?I{0,3})|[0-9]{1,3}"
                    + "|(?:Chapter|Part|\u0413\u043b\u0430\u0432\u0430|\u0427\u0430\u0441\u0442\u044c) (?:[0-9]+|\\p{L}[\\p{L}\\p{M}]*)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private Books() {}

    /** What a list of books shows: the title, and the authors joined by ", " ("" if the format or the book has none). */
    public record Metadata(String title, String author) {}

    /** Whether {@link #open} reads files with the extension of this name, ignoring case; false for null. */
    public static boolean supported(String fileName) {
        if (fileName == null) return false;
        String name = fileName.toLowerCase(Locale.ROOT);
        return name.endsWith(".fb2") || name.endsWith(".zip") || name.endsWith(".epub")
                || name.endsWith(".txt") || name.endsWith(".htm") || name.endsWith(".html");
    }

    // The caller retains ownership of streams passed to open and metadata.
    public static Book open(InputStream in, String fileName) throws IOException {
        return read(in, fileName, null, false, Integer.MAX_VALUE);
    }

    public static Book open(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            return read(in, file.getName(), file, false, Integer.MAX_VALUE);
        }
    }

    /**
     * The title and authors of a book. The caller closes the stream. The text of the book is not parsed into blocks.
     *
     * @param fileName the name of the file; it is the title of a TXT book
     * @throws IOException if the book cannot be read or is damaged
     */
    public static Metadata metadata(InputStream in, String fileName) throws IOException {
        Book book = read(in, fileName, null, true, Integer.MAX_VALUE);
        return new Metadata(book.title, book.author);
    }

    /**
     * The book with the beginning of its text only, many times faster than {@link #open}: for a list of many books, or to tell what
     * a text is like. The title, the authors and a declared language are those of the whole book. The contents are empty. A damage
     * further on in the file is not noticed. The caller closes the stream.
     *
     * @param characters the text ends with the block that reaches so many; a TXT book comes whole. An HTML book that does not
     *                   name its encoding is read to the end for it, but its text ends as asked
     * @throws IOException if the book cannot be read or is damaged
     */
    public static Book beginning(InputStream in, String fileName, int characters) throws IOException {
        if (characters <= 0) throw new IllegalArgumentException("characters: " + characters);
        Book book = read(in, fileName, null, false, Math.min(characters, Integer.MAX_VALUE - 1));   // the largest one means the whole book
        return new Book(book.title, book.author, book.lang, book.blocks, List.of());
    }

    private static Book read(InputStream in, String fileName, File file, boolean meta, int limit) throws IOException {
        BufferedInputStream buffered = buffered(in);
        byte[] prefix = prefix(buffered);
        if (isZip(prefix)) {
            if (file != null) return readZip(file, meta, limit);
            // ZipFile provides random access without inflating unrelated resources.
            File temp = File.createTempFile("reader-book-", ".zip");
            try {
                Files.copy(buffered, temp.toPath(), StandardCopyOption.REPLACE_EXISTING);
                return readZip(temp, meta, limit);
            } finally {
                Files.deleteIfExists(temp.toPath());
            }
        }
        Format format = plainFormat(prefix, fileName);
        if (starts(prefix, '%', 'P', 'D', 'F', '-') || format == Format.TXT && binary(prefix)) throw new IOException("Not a book in a supported format");
        return switch (format) {
            case FB2 -> Fb2Book.read(reader(buffered, prefix, false), meta, limit);
            case HTML -> HtmlBook.read(htmlReader(buffered, prefix, meta), meta, limit);
            default -> TxtBook.read(buffered, fileName, meta);
        };
    }

    private static Book readZip(File file, boolean meta, int limit) throws IOException {
        try (ZipFile zip = openZip(file)) {
            if (zipFormat(zip) == Format.EPUB) return EpubBook.read(zip, meta, limit);
            for (Enumeration<? extends ZipEntry> entries = zip.entries(); entries.hasMoreElements();) {
                ZipEntry entry = entries.nextElement();
                if (!entry.isDirectory() && entry.getName().toLowerCase(Locale.ROOT).endsWith(".fb2")) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        return Fb2Book.read(reader(in, false), meta, limit);
                    }
                }
            }
            throw new IOException("ZIP does not contain an FB2 book");
        }
    }

    static Format format(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            byte[] prefix = readPrefix(in, PREFIX_SIZE);
            if (!isZip(prefix)) return plainFormat(prefix, file.getName());
        }
        try (ZipFile zip = openZip(file)) {
            return zipFormat(zip);
        }
    }

    private static ZipFile openZip(File file) throws IOException {
        try {
            return new ZipFile(file);
        } catch (ZipException | IllegalArgumentException first) {
            try {
                return new ZipFile(file, Charset.forName("CP866"));
            } catch (IOException | IllegalArgumentException retry) {
                retry.addSuppressed(first);
                throw retry;
            }
        }
    }

    private static Format zipFormat(ZipFile zip) throws IOException {
        if (zip.getEntry("META-INF/container.xml") != null) return Format.EPUB;
        ZipEntry mime = zip.getEntry("mimetype");
        if (mime != null) {
            try (InputStream in = zip.getInputStream(mime)) {
                String type = Whitespace.strip(new String(readPrefix(in, 64), StandardCharsets.US_ASCII));
                if (type.equals("application/epub+zip")) return Format.EPUB;
            }
        }
        return Format.FB2_ZIP;
    }

    private static boolean isZip(byte[] prefix) {
        return prefix.length >= 4 && prefix[0] == 'P' && prefix[1] == 'K'
                && ((prefix[2] == 3 && prefix[3] == 4) || (prefix[2] == 5 && prefix[3] == 6));
    }

    private static Format plainFormat(byte[] prefix, String fileName) {
        Encoding encoding = unicodePrefix(prefix);
        String start = new String(prefix, encoding.bom, prefix.length - encoding.bom, encoding.charset);
        if (FB2.matcher(start).find()) return Format.FB2;
        if (HTML.matcher(start).find() || HTML_DOCTYPE.matcher(start).find()) return Format.HTML;
        String name = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if ((name.endsWith(".htm") || name.endsWith(".html")) && TAG.matcher(start).find() && !binary(prefix)) return Format.HTML;
        return Format.TXT;
    }

    /** Many zero bytes without the mark of UTF-16 or UTF-32, or many control characters; stray ones do not make a text unreadable. */
    private static boolean binary(byte[] prefix) {
        if (unicodePrefix(prefix).bom > 0) return false;
        int zeros = 0, controls = 0;
        for (byte b : prefix) {
            if (b == 0) zeros++;
            else if (b > 0 && b < ' ' && b != '\t' && b != '\n' && b != '\r' && b != '\f' && b != 0x0B) controls++;
        }
        return zeros * 100 > prefix.length || controls * 20 > prefix.length;   // a tenth in packed or damaged data
    }

    static Reader reader(InputStream in, boolean html) throws IOException {
        BufferedInputStream buffered = buffered(in);
        return reader(buffered, prefix(buffered), html);
    }

    private static Reader reader(InputStream in, byte[] prefix, boolean html) throws IOException {
        Encoding encoding = unicodePrefix(prefix);
        Charset charset = encoding.charset;
        if (encoding.bom > 0) {
            new DataInputStream(in).readFully(new byte[encoding.bom]);
        } else if (charset.equals(StandardCharsets.UTF_8)) {
            String declared = declaredEncoding(prefix, html);
            if (declared != null) charset = charset(declared);
        }
        return new InputStreamReader(in, charset);
    }

    /** A page saved from an old site may not name its encoding. */
    private static Reader htmlReader(InputStream in, byte[] prefix, boolean meta) throws IOException {
        Encoding encoding = unicodePrefix(prefix);
        if (encoding.bom > 0 || !encoding.charset.equals(StandardCharsets.UTF_8) || declaredEncoding(prefix, true) != null)
            return reader(in, prefix, true);
        if (!meta) return new StringReader(decode(readAll(in)));
        byte[] head = readPrefix(in, HEAD_SIZE);
        int length = head.length;
        // A letter cut in the middle would count as a broken one
        if (length == HEAD_SIZE) while (length > 0 && head[length - 1] < 0) length--;
        return new StringReader(decode(Arrays.copyOf(head, length)));
    }

    /** null if the document names none. */
    private static String declaredEncoding(byte[] prefix, boolean html) {
        String start = COMMENT.matcher(new String(prefix, StandardCharsets.ISO_8859_1)).replaceAll(" ");
        Matcher declaration = XML_ENCODING.matcher(start);
        if (declaration.find()) return declaration.group(1);
        Matcher meta = HTML_ENCODING.matcher(start);
        return html && meta.find() ? meta.group(1) : null;
    }

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
        return bytes.toByteArray();
    }

    /** Text which does not name its encoding: UTF-8, also with a few broken characters, else windows-1251 or windows-1252. */
    static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException invalidUtf8) {
            String text = new String(bytes, StandardCharsets.UTF_8);
            int broken = 0, good = 0;
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) == '\ufffd') broken++;
                else if (text.charAt(i) > 127) good++;
            }
            if (good > broken) return text;
            String cyrillic = new String(bytes, Charset.forName("windows-1251"));
            return western(cyrillic) ? new String(bytes, Charset.forName("windows-1252")) : cyrillic;
        }
    }

    /**
     * Whether a text read as windows-1251 is a Western one: its accented letters came out as Cyrillic ones inside Latin words
     * (caf\u0439). Russian words are whole; a single letter says nothing, it can be a sign like the pound.
     */
    private static boolean western(String text) {
        int whole = 0, mixed = 0;
        for (int i = 0; i < text.length();) {
            int latin = 0, cyrillic = 0;
            for (; i < text.length() && Character.isLetter(text.charAt(i)); i++) {
                if (text.charAt(i) < 128) latin++;
                else cyrillic++;
            }
            if (latin > 0 && cyrillic > 0) mixed++;
            else if (cyrillic > 1) whole++;
            i++;
        }
        return mixed > whole || whole == 0;
    }

    private static Charset charset(String name) throws IOException {
        try {
            return Charset.forName(name);
        } catch (IllegalArgumentException error) {
            throw new IOException("Unsupported book encoding " + name, error);
        }
    }

    private static BufferedInputStream buffered(InputStream in) {
        return in instanceof BufferedInputStream buffered ? buffered : new BufferedInputStream(in, 16384);
    }

    private static byte[] prefix(BufferedInputStream in) throws IOException {
        in.mark(PREFIX_SIZE);
        byte[] prefix = readPrefix(in, PREFIX_SIZE);
        in.reset();
        return prefix;
    }

    private static byte[] readPrefix(InputStream in, int limit) throws IOException {
        byte[] bytes = new byte[limit];
        int length = 0;
        while (length < limit) {
            int count = in.read(bytes, length, limit - length);
            if (count == -1) return Arrays.copyOf(bytes, length);
            length += count;
        }
        return bytes;
    }

    record Encoding(Charset charset, int bom) {}

    static Encoding unicodePrefix(byte[] prefix) {
        if (starts(prefix, 0x00, 0x00, 0xfe, 0xff)) return new Encoding(Charset.forName("UTF-32BE"), 4);
        if (starts(prefix, 0xff, 0xfe, 0x00, 0x00)) return new Encoding(Charset.forName("UTF-32LE"), 4);
        if (starts(prefix, 0xef, 0xbb, 0xbf)) return new Encoding(StandardCharsets.UTF_8, 3);
        if (starts(prefix, 0xfe, 0xff)) return new Encoding(StandardCharsets.UTF_16BE, 2);
        if (starts(prefix, 0xff, 0xfe)) return new Encoding(StandardCharsets.UTF_16LE, 2);
        if (starts(prefix, 0x00, 0x3c, 0x00)) return new Encoding(StandardCharsets.UTF_16BE, 0);
        if (starts(prefix, 0x3c, 0x00) && prefix.length > 2 && prefix[2] != 0)
            return new Encoding(StandardCharsets.UTF_16LE, 0);
        return new Encoding(StandardCharsets.UTF_8, 0);
    }

    private static boolean starts(byte[] prefix, int... bytes) {
        if (prefix.length < bytes.length) return false;
        for (int i = 0; i < bytes.length; i++) {
            if ((prefix[i] & 255) != bytes[i]) return false;
        }
        return true;
    }

    static String declaredLanguage(String value) {
        Matcher matcher = LANGUAGE.matcher(Whitespace.strip(value));
        return matcher.find() ? matcher.group().toLowerCase(Locale.ROOT) : "";
    }

    static String language(String declared, Letters letters) {
        String lang = declaredLanguage(declared);
        return lang.isEmpty() ? (letters.mostlyCyrillic() ? "ru" : "en") : lang;
    }

    /** The letters of a book which declares no language: one Russian note or look-alike letter must not decide it. */
    static final class Letters {
        private int all, cyrillic;

        void add(String text) {
            for (int at = 0; at < text.length();) {
                int cp = text.codePointAt(at);
                if (Character.isLetter(cp)) {
                    all++;
                    if (Character.UnicodeScript.of(cp) == Character.UnicodeScript.CYRILLIC) cyrillic++;
                }
                at += Character.charCount(cp);
            }
        }

        boolean mostlyCyrillic() {
            return cyrillic > all - cyrillic;
        }
    }

    static List<TocEntry> headings(List<Block> blocks) {
        List<TocEntry> toc = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            if (block.kind == Block.HEADING) toc.add(new TocEntry(block.text, block.level, i));
        }
        return toc;
    }

    static List<TocEntry> inferChapters(List<Block> blocks, String title) {
        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            if (block.kind == Block.HEADING && (i != 0 || !block.text.equalsIgnoreCase(title))) {
                return List.of();
            }
        }
        List<TocEntry> toc = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            if (block.kind == Block.PARAGRAPH && !block.text.isEmpty() && block.text.length() <= 40
                    && CHAPTER_LABEL.matcher(block.text).matches()) {
                blocks.set(i, new Block(Block.HEADING, 1, block.text, block.styles));
                toc.add(new TocEntry(block.text, 1, i));
            }
        }
        return toc;
    }
}
