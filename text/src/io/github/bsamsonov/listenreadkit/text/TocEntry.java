package io.github.bsamsonov.listenreadkit.text;

public final class TocEntry {
    public final String title;
    public final int level, block;

    public TocEntry(String title, int level, int block) {
        this.title = title;
        this.level = level;
        this.block = block;
    }
}
