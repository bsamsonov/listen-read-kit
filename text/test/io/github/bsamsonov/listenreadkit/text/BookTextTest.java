package io.github.bsamsonov.listenreadkit.text;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;

final class BookTextTest {
    public static void main(String[] args) {
        StringWriter out = new StringWriter();
        try (PrintWriter writer = new PrintWriter(out)) {
            BookText.write(new Book("Title", "Author", "en", List.of(
                    new Block(Block.HEADING, 1, "One", new int[0]),
                    new Block(Block.PARAGRAPH, 0, "a\tb\nc\\d \\t", new int[0]),
                    new Block(Block.EMPTY, 0, "", new int[0])), List.of()), writer);
        }
        eq("#Title\tAuthor\ten\n"
                + "0\t1\tOne\n"
                + "1\t0\ta\\tb\\nc\\\\d \\\\t\n"
                + "2\t6\t\n", out.toString().replace(System.lineSeparator(), "\n"));
        System.out.println("BookTextTest: ok");
    }
}
