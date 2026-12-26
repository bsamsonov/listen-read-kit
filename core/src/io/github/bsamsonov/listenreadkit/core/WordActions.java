package io.github.bsamsonov.listenreadkit.core;

import java.util.regex.Pattern;

@Internal
public final class WordActions {
    private static final Pattern BREAKS = Pattern.compile("\\R|[\\t\\p{Zs}]"), SPACES = Pattern.compile(" {2,}");

    private WordActions() {}

    /**
     * The translation the reader has typed or pasted, as one line without spaces around it; empty if there is none.
     */
    public static String ownTranslation(String typed) {
        return typed == null ? "" : line(typed);
    }

    /** One line: with a line break left in it a phrase would not find itself among the saved ones. */
    public static String line(String text) {
        return Whitespace.strip(BREAKS.matcher(text).replaceAll(" "));
    }

    /**
     * What a word or a phrase is recognized by among the saved ones, to be compared ignoring case: a book has typographic
     * apostrophes and may have two spaces in a row, the answer of an online source has neither.
     */
    static String key(String word) {
        return SPACES.matcher(line(word)).replaceAll(" ").replace('\u2019', '\'');
    }

    /**
     * Whether an answer of a source may take the place of the open field for an own translation: what is typed there stays.
     * The answer may have been asked for before the field was opened.
     */
    public static boolean canReplaceField(String ownTranslation) {
        return ownTranslation.isEmpty();
    }

    /**
     * Whether the card tells what has become of a word sent to Anki. {@code changed}: its translation has been changed since, so
     * "Added" would be read as said of the new one. A refusal is told all the same.
     */
    public static boolean tells(AnkiResult result, boolean changed) {
        return !changed || result != AnkiResult.ADDED && result != AnkiResult.DUPLICATE;
    }
}
