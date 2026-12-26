# Module `text`: reading books

The `text` module turns an EPUB, FB2, HTML or plain text book into a list of text blocks with bold and italic runs and a table of contents. The package is `io.github.bsamsonov.listenreadkit.text`. It depends on the `core` module and on the Java library only. It does not need Android. Add `core/src` and `text/src` to the source paths of your build, see [Using the kit](../../README.md#using-the-kit).

## At a glance

| Class | What it is for |
|---|---|
| `Books` | Opens a book, or reads only its title and authors |
| `Books.Metadata` | Title and authors for a list of books |
| `Book` | The result: title, author, language, blocks, table of contents |
| `Block` | One paragraph, heading, verse line and so on, with its styles |
| `TocEntry` | One entry of the table of contents |
| `TocTree` | Expand and collapse state for a table of contents on screen |
| `Markup.isSpace` | The space test that the parsers use |

## Opening a book: `Books`

`Books` has only static methods.

| Method | Result |
|---|---|
| `static Book open(File file) throws IOException` | The whole book |
| `static Book open(InputStream in, String fileName) throws IOException` | The whole book from a stream |
| `static Metadata metadata(InputStream in, String fileName) throws IOException` | Title and authors only |
| `static Book beginning(InputStream in, String fileName, int characters) throws IOException` | The book with the first so many characters of its text, up to the end of a block; the contents are empty, and a damage further on is not noticed. A TXT book comes whole, and an HTML book that does not name its encoding is read to the end to find it. `characters` must be positive |
| `static boolean supported(String fileName)` | `true` if `open` reads files with this extension, ignoring case; `false` for `null` |

None of them returns `null`.

The format is taken from the content; `fileName` only helps to tell HTML without an `<html>` tag from plain text. It is also the title of a TXT book. The title is the name after the last `/` or `\`, without the extension. A `null` name is accepted and gives an empty TXT title. `open(File)` uses the name of the file.

`Books.Metadata` is a record with `String title()` and `String author()`. Both are non-null and may be empty. Several authors are joined by `", "`. `metadata` does not build blocks. It stops early when the format allows it, but it may read the whole book, for example to look for the authors.

### Contracts

- **Threads.** The calls are synchronous and have no callbacks. They read from disk or from your stream and parse on the calling thread, so do not call them on the Android main thread. The parsers currently keep no shared mutable state, so separate calls may run in parallel.
- **Cancellation.** There is no progress report and no way to cancel.
- **Streams.** You close the stream that you pass. The kit reads it through a buffer, so do not rely on its position afterwards. `open(File)` closes what it opens.
- **Temporary files.** A ZIP book (EPUB or zipped FB2) given as a stream is first copied whole into a file in the default temporary directory of Java. The file is deleted before the call returns. This also happens in `metadata`. `open(File)` reads the ZIP file in place.
- **Permissions.** The module asks for none. Access to the file or the stream is the job of the host.

### Exceptions

`IOException` is thrown when:

- the file or stream cannot be read (`FileNotFoundException` for a missing file);
- a ZIP archive is damaged;
- a ZIP archive is not an EPUB and has no `.fb2` entry;
- an EPUB has no package document or no root file, or the container points to a missing entry;
- a document declares an encoding that Java does not support;
- the file is a PDF, or a binary file with many zero bytes at its start.

Damaged markup is not an error. The parser recovers and returns what it could read, which may be an empty block list. A file of another unknown type is read as plain text and may give unreadable blocks. A `null` file or stream is a programming error (`NullPointerException`). A very large book may end in `OutOfMemoryError`.

## Supported formats

The format is detected from the content: the ZIP signature, or the first 4096 bytes.

| Content | Read as |
|---|---|
| ZIP with `META-INF/container.xml`, or with a `mimetype` entry `application/epub+zip` | EPUB |
| Any other ZIP | The first entry whose name ends in `.fb2` |
| A `FictionBook` tag in the first 4096 bytes | FB2 |
| An `html` tag in the first 4096 bytes, or `<!DOCTYPE html>` at the start | HTML |
| Any tag in the first 4096 bytes of a file named `.htm` or `.html` | HTML |
| A PDF signature, or many zero bytes without a byte order mark | `IOException` |
| Everything else | Plain text |

The extensions that match these formats are `.fb2`, `.zip` (for `.fb2.zip`), `.epub`, `.htm`, `.html` and `.txt`; use them to filter a file list.

What each format gives:

| | Title and author | Table of contents | Left out |
|---|---|---|---|
| EPUB | From the package metadata | The navigation document, else the NCX, else chapter labels or headings | Documents outside the spine, images, SVG, scripts, styles |
| FB2 | `title-info`: book title; first, middle and last name of each author | Section titles | Annotation, bodies named `notes` or `comments`, binaries, images, authors that have only a nickname |
| HTML | `<title>`; the author is always empty | Chapter labels, else headings | `<head>` text, SVG, scripts, styles, images |
| TXT | The file name; the author is always empty | Chapter labels | Nothing |

A title is empty when the book has none. There is no fallback to the file name, except for TXT.

**Chapter labels.** Some books have chapters without heading markup. If a book has no heading other than a first one equal to its title, a short paragraph (40 characters at most) that is only a chapter label becomes a level 1 heading. A label is a number up to three digits, a Roman numeral up to L, or `Chapter`, `Part` or their Russian equivalents followed by a number or a word. This applies to HTML, TXT and EPUB. In EPUB it replaces the book's own table of contents only when that has one entry or none.

**EPUB headings.** When the table of contents has two or more entries, a paragraph that matches the text of its entry becomes a heading, and a heading that is only a note number and has no entry becomes a `SUBTITLE`. A `div` with the class `title`, or `title` followed by a number, is read as a heading (also in HTML). DRM and encryption are not handled.

## Encodings

| Format | How the encoding is chosen |
|---|---|
| FB2, HTML, XML documents of an EPUB | A byte order mark (UTF-8, UTF-16, UTF-32); else UTF-16 recognised by its `<`; else the encoding of the XML declaration; else, for HTML, `<meta charset=...>`; else UTF-8. An HTML book, but not a document of an EPUB, falls back to windows-1251 or windows-1252 as TXT does |
| TXT | A byte order mark (UTF-8, UTF-16, UTF-32); else UTF-8. A file without a mark is read as windows-1251 when, taken for UTF-8, it has at least as many broken characters as good ones outside ASCII; as windows-1252 instead when more words mix Latin letters with Cyrillic ones than are wholly Cyrillic, or none is |
| Names inside a ZIP | UTF-8, else CP866 |

UTF-16 and UTF-32 plain text without a byte order mark is not supported. FB2 in a legacy encoding that does not declare it is decoded as UTF-8, and the letters are lost.

## Size limits

The module sets no limit on the size of a file, an archive entry or the number of blocks. The whole book is held in memory. A TXT book is read into memory as bytes and then as text before it is split, so it needs several times its size while it is opened. If your app accepts arbitrary files, check the size first.

## The book model: `Book`

| Field | Meaning |
|---|---|
| `String title` | May be empty |
| `String author` | Authors joined by `", "`; may be empty |
| `String lang` | A lower case primary language code such as `en` or `ru` |
| `List<Block> blocks` | The text in reading order; unmodifiable; may be empty |
| `List<TocEntry> toc` | Unmodifiable; empty when no contents were found |

`lang` is the declared language without the region. When the book declares none, or for TXT, it is `ru` if more than half of the letters in the text of the book are Cyrillic and `en` otherwise. It is a guess, not a language detector.

The public constructor `Book(title, author, lang, blocks, toc)` copies both lists. It throws `NullPointerException` for a `null` list or element.

A `Book` from `Books` does not change and can be shared between threads. It holds no open files, so there is nothing to close.

The index of a block in `blocks` is the natural reading position: the table of contents uses it. The kit does not store it, and nothing promises that the same file gives the same numbering in another version of the kit.

## Blocks and styles: `Block`

| Field or method | Meaning |
|---|---|
| `int kind` | One of the constants below |
| `int level` | For a heading, its depth, 1 for the outermost; 0 for other kinds |
| `String text` | The text of the block, without markup |
| `int[] styles()` | Bold and italic runs; a new copy on each call, empty when there are none |

| `kind` | Meaning |
|---|---|
| `PARAGRAPH` | Ordinary text |
| `HEADING` | A title |
| `SUBTITLE` | A subtitle inside a section; does not start a contents entry |
| `POEM` | A verse line or other text of a poem |
| `EPIGRAPH` | Text of an epigraph |
| `CITE` | A quotation |
| `EMPTY` | A blank line with an empty `text` |

`EPIGRAPH`, `POEM`, `SUBTITLE` and `EMPTY` come from FB2 (`SUBTITLE` also from the EPUB note number rule). HTML and EPUB give `PARAGRAPH`, `HEADING` and `CITE` (for `blockquote`). TXT gives paragraphs and inferred headings.

In the text of parsed blocks, each run of white space, non-breaking spaces included, is one ordinary space. There is no space at either end, and soft hyphens are removed. In TXT, lines are joined into one paragraph if blank lines separate paragraphs; otherwise each line is a block.

`styles()` returns triples `{start, end, mask}`. The offsets are UTF-16 indexes into `text`, the end is exclusive, and the mask combines `BOLD` and `ITALIC`. The runs are in text order and do not overlap. Only the `b`, `strong`, `i` and `em` elements (HTML, EPUB) and `strong` and `emphasis` (FB2) are read; CSS is ignored.

The public constructor `Block(kind, level, text, styles)` accepts `null` styles. It checks nothing and currently keeps your array without copying it.

## Table of contents: `TocEntry` and `TocTree`

`TocEntry` has three fields: `String title`, `int level` (1 is the outermost in parsed books; levels may skip numbers) and `int block`, an index into `Book.blocks`. The constructor is `TocEntry(title, level, block)`.

In an EPUB the entry comes from the book's own contents. The block it points to need not be a `HEADING`, and its text and level may differ from those of the entry. Entries with no label or with a target that cannot be found are dropped.

`TocTree` holds the state of a contents screen.

| Member | Meaning |
|---|---|
| `TocTree(List<TocEntry> entries, int currentBlock)` | Builds the tree. An entry is a child of the nearest earlier entry with a smaller level |
| `current` | The entry with the greatest `block <= currentBlock`, the last of several; `null` if there is none |
| `visible()` | A new list of the nodes to show, in order; empty for an empty table |
| `toggle(node)` | Opens or closes a node that has children; does nothing for a leaf |

| `TocTree.Node` field | Meaning |
|---|---|
| `entry` | The `TocEntry` |
| `depth` | 0 for a root; use it for indentation |
| `parent` | The node above, `null` for a root. Read only |
| `hasChildren` | Whether entries are nested in this one. Read only |
| `expanded` | Whether the children are shown. A writable field; change it through `toggle` |

At the start, the roots and the path to `current`, including `current` itself, are expanded. `current` is fixed at construction: build a new tree when the reading position moves. The entries need not be sorted by `block`: an EPUB may list them in another order. `TocTree` is not thread-safe; use it from one thread.

## `Markup.isSpace`

`static boolean isSpace(char c)` is `true` for `Character.isWhitespace`, `Character.isSpaceChar` (non-breaking spaces included) and U+0085. A soft hyphen is not a space. Use it when your word boundaries must agree with the parsed text. The rest of `Markup` is not public API.

## Examples

### Open a file and walk the book

```java
Book book = Books.open(file);
for (TocEntry entry : book.toc) {
    Block target = book.blocks.get(entry.block);
    System.out.println("  ".repeat(entry.level - 1) + entry.title + " -> " + target.text);
}
for (int i = 0; i < book.blocks.size(); i++) {
    Block block = book.blocks.get(i);
    boolean heading = block.kind == Block.HEADING;
    System.out.println(i + (heading ? " h" + block.level + " " : " ") + block.text);
}
```

### Open a book picked by the user

```java
/** Call it on a background thread. */
static Book open(ContentResolver resolver, Uri uri) throws IOException {
    String name = displayName(resolver, uri);
    try (InputStream in = resolver.openInputStream(uri)) {
        if (in == null) throw new IOException("No stream for " + uri);
        return Books.open(in, name);
    }
}
```

`displayName` queries `OpenableColumns.DISPLAY_NAME` and falls back to the last path segment of the URI.

### One row of a book list

```java
static String row(InputStream source, String fileName) {
    try (InputStream in = source) {
        Books.Metadata metadata = Books.metadata(in, fileName);
        String title = metadata.title().isEmpty() ? fileName : metadata.title();
        return metadata.author().isEmpty() ? title : title + " / " + metadata.author();
    } catch (IOException error) {
        return fileName + " (cannot be read)";
    }
}
```

### Apply styles

```java
static List<String> runs(Block block) {
    List<String> result = new ArrayList<>();
    int[] styles = block.styles();
    for (int i = 0; i < styles.length; i += 3) {
        String part = block.text.substring(styles[i], styles[i + 1]);
        boolean bold = (styles[i + 2] & Block.BOLD) != 0;
        boolean italic = (styles[i + 2] & Block.ITALIC) != 0;
        result.add((bold ? "bold " : "") + (italic ? "italic " : "") + part);
    }
    return result;
}
```

### Show the contents

```java
static void print(TocTree tree) {
    for (TocTree.Node node : tree.visible()) {
        String mark = !node.hasChildren ? "  " : node.expanded ? "- " : "+ ";
        String current = node == tree.current ? " *" : "";
        System.out.println("  ".repeat(node.depth) + mark + node.entry.title + current);
    }
}
```

## Book text for tools

`bash tools/book_text.sh <book>` compiles the needed sources into `build/cli` of the kit when they changed, then prints the book to standard output as UTF-8 TSV. It needs a JDK with `javac` and `java` on the path. The class behind it is `BookText` in `text/cli`; it is not in `text/src`, so it is not part of your app. The first line is `#title`, author and language. Each further line is the block index, the number of its `kind`, and the text. A backslash, a tab and a newline are written as `\\`, `\t` and `\n`. Styles, levels and the table of contents are not written. See also [Book text for tools](../../README.md#book-text-for-tools).
