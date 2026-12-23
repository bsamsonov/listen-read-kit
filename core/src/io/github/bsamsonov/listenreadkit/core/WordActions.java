package io.github.bsamsonov.listenreadkit.core;

import java.util.function.Function;

@Internal
public final class WordActions {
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
        return Whitespace.strip(text.replaceAll("\\R|[\\t\\p{Zs}]", " "));
    }

    /** With the field for an own translation open: a phrase needs one, a single word can go to the file without it. */
    public static boolean canSave(boolean phrase, String ownTranslation) {
        return !phrase || !ownTranslation.isEmpty();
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
