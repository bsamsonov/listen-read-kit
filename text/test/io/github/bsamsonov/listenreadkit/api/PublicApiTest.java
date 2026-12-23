package io.github.bsamsonov.listenreadkit.api;

import io.github.bsamsonov.listenreadkit.core.Card;
import io.github.bsamsonov.listenreadkit.text.Block;
import io.github.bsamsonov.listenreadkit.text.Book;
import io.github.bsamsonov.listenreadkit.text.Books;
import io.github.bsamsonov.listenreadkit.text.TocEntry;
import io.github.bsamsonov.listenreadkit.text.TocTree;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.util.List;

/** What a host reaches from a package of its own: the test compiles only while these members are public. */
final class PublicApiTest {
    public static void main(String[] args) throws Exception {
        TocTree tree = new TocTree(List.of(new TocEntry("Part", 0, 1), new TocEntry("Chapter", 1, 2)), 2);
        TocTree.Node root = tree.visible().get(0);
        if (!Books.supported("A.EPUB") || Books.supported("a.pdf") || tree.current.parent != root || !root.hasChildren
                || !Modifier.isFinal(TocTree.Node.class.getField("hasChildren").getModifiers())) {
            throw new AssertionError("Books.supported or TocTree.Node");
        }
        Books.Metadata metadata = Books.metadata(new ByteArrayInputStream(new byte[0]), "Name.txt");
        Book book = new Book("t", "a", "en", List.of(new Block(Block.POEM, 0, "x", new int[]{0, 1, Block.BOLD | Block.ITALIC})), List.of());
        Card card = new Card("word", "ipa", "translation", "example", "source");
        String seen = metadata.title() + "|" + metadata.author() + "|" + book.author + "|" + book.blocks.get(0).level
                + "|" + book.blocks.get(0).styles()[2] + "|" + card.ipa + "|" + card.example + "|" + card.source;
        if (!seen.equals("Name||a|0|3|ipa|example|source")) throw new AssertionError(seen);
        System.out.println("PublicApiTest: ok");
    }
}
