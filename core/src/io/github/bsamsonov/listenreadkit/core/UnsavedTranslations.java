package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * The reader's own translations which the file has not taken, for example because the phone is full. The field they were typed
 * in is closed by then, so they are kept in memory: the card shows them as the others, and they are written when it can be done.
 */
@Internal
public final class UnsavedTranslations {
    private record Typed(String word, String lang, String translation) {
        /** The comparison of the file: with another one an older text could come back over a newer. */
        boolean is(String otherWord, String otherLang) {
            return Objects.equals(lang, otherLang) && WordActions.key(word).equalsIgnoreCase(WordActions.key(otherWord));
        }
    }

    /** {@code changed}: the file is not as it was; {@code replaced}: an earlier translation was replaced. */
    public record Stored(boolean changed, boolean replaced) {}

    private final List<Typed> kept = new ArrayList<>();

    /** As {@link OwnTranslations#put}; what could not be written is kept. */
    public synchronized Stored put(OwnTranslations own, String word, String lang, String translation, LocalDate changed)
            throws IOException {
        try {
            Stored stored = store(own, new Typed(word, lang, translation), changed);
            kept.removeIf(t -> t.is(word, lang));
            return stored;
        } catch (IOException | RuntimeException e) {
            String text = WordActions.ownTranslation(translation);
            if (!text.isEmpty()) {
                kept.removeIf(t -> t.is(word, lang));
                kept.add(new Typed(word, lang, text));
            }
            throw e;
        }
    }

    private static Stored store(OwnTranslations own, Typed typed, LocalDate changed) throws IOException {
        boolean known = own.find(typed.word, typed.lang) != null;
        boolean replaced = own.put(typed.word, typed.lang, typed.translation, changed);
        return new Stored(replaced || !known, replaced);
    }

    /**
     * Takes back an edit which has been written: {@code before} is the record it replaced, null if there was none. Returns whether
     * the file has changed.
     */
    public synchronized boolean restore(OwnTranslations own, String word, String lang, WordDict.Entry before, LocalDate changed)
            throws IOException {
        if (before == null) {
            kept.removeIf(t -> t.is(word, lang));   // even if the file fails again: the edit would be written later
            boolean written = own.find(word, lang) != null;
            remove(own, word, lang);
            return written;
        }
        List<String> texts = new ArrayList<>();
        for (WordDict.Sense sense : before.senses) texts.add(sense.translations);
        return put(own, word, lang, String.join("; ", texts), changed).changed();
    }

    /** Writes what is kept, if that is possible now. Returns whether the file has changed. */
    public synchronized boolean retry(OwnTranslations own, LocalDate changed) {
        boolean any = false;
        for (Iterator<Typed> i = kept.iterator(); i.hasNext(); ) {
            try {
                any |= store(own, i.next(), changed).changed;
                i.remove();
            } catch (IOException | RuntimeException e) {
                // It stays; the reader has been told. The next one may be shorter and fit
            }
        }
        return any;
    }

    /** What the reader typed last: kept here or in the file. */
    public synchronized WordDict.Entry find(OwnTranslations own, String word, String lang) throws IOException {
        for (Typed t : kept) {
            if (t.is(word, lang)) return new WordDict.Entry(WordActions.line(t.word), List.of(new WordDict.Sense("", "", t.translation)));
        }
        return own.find(word, lang);
    }

    public synchronized void remove(OwnTranslations own, String word, String lang) throws IOException {
        own.remove(word, lang);
        kept.removeIf(t -> t.is(word, lang));
    }
}
