package docs.text;

import io.github.bsamsonov.listenreadkit.text.Books;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class ListBooks {
    static String row(InputStream source, String fileName) {
        try (InputStream in = source) {
            Books.Metadata metadata = Books.metadata(in, fileName);
            String title = metadata.title().isEmpty() ? fileName : metadata.title();
            return metadata.author().isEmpty() ? title : title + " / " + metadata.author();
        } catch (IOException error) {
            return fileName + " (cannot be read)";
        }
    }

    private static InputStream bytes(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) {
        String fb2 = "<FictionBook><description><title-info><book-title>Name</book-title>"
                + "<author><last-name>Doe</last-name><first-name>Jane</first-name></author>"
                + "<author><nickname>nick</nickname></author></title-info></description></FictionBook>";
        if (!row(bytes(fb2), "a.fb2").equals("Name / Jane Doe")) throw new AssertionError("fb2");
        if (!row(bytes("text"), "dir/My book.txt").equals("My book")) throw new AssertionError("txt");
        if (!row(bytes("<html><p>x</p></html>"), "page.html").equals("page.html"))
            throw new AssertionError("no title");
        if (!row(bytes("PK\u0003\u0004 broken"), "b.epub").equals("b.epub (cannot be read)"))
            throw new AssertionError("damaged");
    }
}
