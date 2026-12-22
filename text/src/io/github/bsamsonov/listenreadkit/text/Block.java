package io.github.bsamsonov.listenreadkit.text;

public final class Block {
    public static final int PARAGRAPH = 0, HEADING = 1, SUBTITLE = 2, EPIGRAPH = 4, CITE = 5, EMPTY = 6;
    public static final int POEM = 3;
    /** Bits of a style mask, see {@link #styles()}. */
    public static final int BOLD = 1, ITALIC = 2;

    public final int kind;
    /** The depth of a {@link #HEADING}, 1 for the outermost; 0 for other kinds. */
    public final int level;
    public final String text;
    final int[] styles;

    public Block(int kind, int level, String text, int[] styles) {
        this.kind = kind;
        this.level = level;
        this.text = text;
        this.styles = styles;
    }

    /**
     * The bold and italic runs as triples {start, end, mask}: offsets into {@link #text} in chars, the end exclusive,
     * the mask of {@link #BOLD} and {@link #ITALIC}. The runs are in the order of the text and do not overlap.
     * The result is a copy, empty for a block without styles.
     */
    public int[] styles() { return styles == null ? new int[0] : styles.clone(); }
}
