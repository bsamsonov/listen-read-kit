package io.github.bsamsonov.listenreadkit.core;

import java.io.File;
import java.io.IOException;
import java.util.function.Function;

/** Sends the words saved in {@code words.tsv} to AnkiDroid. */
public final class WordTransfer {
    private WordTransfer() {}

    /**
     * How many words were added, were in Anki already, and were skipped: without a translation or not readable.
     * {@code stopped}: AnkiDroid refused a word, so the rest was not tried.
     */
    public record Counts(int added, int duplicates, int skipped, boolean stopped) {}

    /** Blocking. {@code add} sends one card, for example with {@code AnkiDroid.add}. A missing file has no words. */
    public static Counts toAnki(File words, Function<Card, AnkiResult> add) throws IOException {
        WordActions.Counts counts = WordActions.transfer(new WordsTsv(words).read(), add);
        return new Counts(counts.added(), counts.duplicates(), counts.skipped(), counts.stopped());
    }
}
