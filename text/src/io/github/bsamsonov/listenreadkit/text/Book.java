package io.github.bsamsonov.listenreadkit.text;

import java.util.List;

public final class Book {
    public final String title, author, lang;
    public final List<Block> blocks;
    public final List<TocEntry> toc;

    public Book(String title, String author, String lang, List<Block> blocks, List<TocEntry> toc) {
        this.title = title;
        this.author = author;
        this.lang = lang;
        this.blocks = List.of(blocks.toArray(new Block[0]));
        this.toc = List.of(toc.toArray(new TocEntry[0]));
    }
}
