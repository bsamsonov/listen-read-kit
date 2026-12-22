package io.github.bsamsonov.listenreadkit.text;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

/**
 * A book as TSV on stdout, UTF-8, for tools which need the same text and block numbers as the apps.
 *
 * <p>The first line is {@code #title<TAB>author<TAB>language}. Every next line is one block:
 * {@code index<TAB>kind<TAB>text}, the index from 0, the kind a constant of {@link Block}. In all texts a backslash is
 * written as {@code \\}, a tab as {@code \t} and a newline as {@code \n}. Styles, levels and the table of contents
 * are not written.
 */
public final class BookText {
    private BookText() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            System.err.println("Usage: BookText <book.epub|fb2|fb2.zip|html|txt>");
            System.exit(1);
        }

        Book book = Books.open(new File(args[0]));
        PrintWriter out = new PrintWriter(System.out, false, StandardCharsets.UTF_8);
        write(book, out);
        if (out.checkError()) throw new IOException("Could not write book TSV");
    }

    public static void write(Book book, PrintWriter out) {
        out.println("#" + escape(book.title) + "\t" + escape(book.author) + "\t" + book.lang);
        for (int i = 0; i < book.blocks.size(); i++) {
            Block block = book.blocks.get(i);
            out.println(i + "\t" + block.kind + "\t" + escape(block.text));
        }
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
    }
}
