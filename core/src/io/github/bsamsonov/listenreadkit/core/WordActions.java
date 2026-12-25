package io.github.bsamsonov.listenreadkit.core;

import java.util.function.Function;
import java.util.regex.Pattern;

@Internal
public final class WordActions {
    private static final Pattern BREAKS = Pattern.compile("\\R|[\\t\\p{Zs}]"), SPACES = Pattern.compile(" {2,}");

    private WordActions() {}

    public static boolean toAnki(boolean ankiAvailable, boolean fileOnly) {
        return ankiAvailable && !fileOnly;
    }

    /**
     * The translation the reader has typed or pasted, as one line without spaces around it; empty if there is none.
     */
    public static String ownTranslation(String typed) {
        return typed == null ? "" : line(typed);
    }

    /** One line for the file and for Anki alike: with a line break left in one of them a phrase would not find itself in the other. */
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

    /** With the field for an own translation open: a phrase needs one, a single word can go to the file without it. */
    public static boolean canSave(boolean phrase, String ownTranslation) {
        return !phrase || !ownTranslation.isEmpty();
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

    /** {@code stopped}: AnkiDroid refused a word (gone, no access, provider error), so the rest was not tried. */
    public record Counts(int added, int duplicates, int skipped, boolean stopped) {}

    public static Counts transfer(WordsTsv.Rows rows, Function<Card, AnkiResult> add) {
        int added = 0, duplicates = 0, skipped = rows.malformed();
        for (Card card : rows.cards()) {
            if (Whitespace.isBlank(card.word) || Whitespace.isBlank(card.translation)) {
                skipped++;
                continue;
            }
            switch (add.apply(card)) {
                case ADDED -> added++;
                case DUPLICATE -> duplicates++;
                default -> {
                    // Not a problem of this word: the next ones would fail the same way, each after a retry pause.
                    return new Counts(added, duplicates, skipped, true);
                }
            }
        }
        return new Counts(added, duplicates, skipped, false);
    }
}
