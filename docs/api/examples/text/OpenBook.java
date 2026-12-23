package docs.text;

import io.github.bsamsonov.listenreadkit.text.Block;
import io.github.bsamsonov.listenreadkit.text.Book;
import io.github.bsamsonov.listenreadkit.text.Books;
import io.github.bsamsonov.listenreadkit.text.TocEntry;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class OpenBook {
    public static void main(String[] args) throws IOException {
        Path path = Files.createTempFile("sample", ".html");
        try {
            Files.writeString(path, "<html lang=en-GB><title>Sample</title>"
                    + "<h1>One</h1><p>First&nbsp;&nbsp;paragraph.</p><h2>Two</h2><p>Second.</p></html>");
            File file = path.toFile();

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

            if (!book.title.equals("Sample") || !book.author.isEmpty() || !book.lang.equals("en"))
                throw new AssertionError("metadata");
            if (book.blocks.size() != 4 || book.toc.size() != 2 || book.toc.get(1).level != 2
                    || book.toc.get(1).block != 2) throw new AssertionError("structure");
            if (!book.blocks.get(1).text.equals("First paragraph.")) throw new AssertionError("spaces");
            try {
                book.blocks.clear();
                throw new AssertionError("mutable");
            } catch (UnsupportedOperationException expected) {
                System.out.println("read only");
            }
        } finally {
            Files.delete(path);
        }
    }
}
