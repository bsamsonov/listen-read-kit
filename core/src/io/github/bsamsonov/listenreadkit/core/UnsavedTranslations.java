package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The reader's own translations which the file has not taken, for example because the phone is full. The field they were typed
 * in is closed by then, so they are kept in memory: the card shows them as the others, and they are written when it can be done.
 */
@Internal
public final class UnsavedTranslations {
    private record Typed(String word, String lang, String translation) {}

    /** {@code changed}: the file is not as it was; {@code replaced}: an earlier translation was replaced. */
    public record Stored(boolean changed, boolean replaced) {}

    private final Map<List<String>, Typed> kept = new LinkedHashMap<>();

    private static List<String> key(String word, String lang) {
        return List.of(WordActions.key(word).toLowerCase(Locale.ROOT), lang);
    }

    /** As {@link OwnTranslations#put}; what could not be written is kept. */
    public synchronized Stored put(OwnTranslations own, String word, String lang, String translation, LocalDate changed)
            throws IOException {
        try {
            Stored stored = store(own, new Typed(word, lang, translation), changed);
            kept.remove(key(word, lang));
            return stored;
        } catch (IOException | RuntimeException e) {
            String text = WordActions.ownTranslation(translation);
            if (!text.isEmpty()) kept.put(key(word, lang), new Typed(word, lang, text));
            throw e;
        }
    }

    private static Stored store(OwnTranslations own, Typed typed, LocalDate changed) throws IOException {
        boolean known = own.find(typed.word, typed.lang) != null;
        boolean replaced = own.put(typed.word, typed.lang, typed.translation, changed);
        return new Stored(replaced || !known, replaced);
    }

    /** Writes what is kept, if that is possible now. Returns whether the file has changed. */
    public synchronized boolean retry(OwnTranslations own, LocalDate changed) {
        boolean any = false;
        for (Iterator<Typed> i = kept.values().iterator(); i.hasNext(); ) {
            try {
                any |= store(own, i.next(), changed).changed;
                i.remove();
            } catch (IOException | RuntimeException e) {
                break;   // the next one would fail the same way; the reader has been told
            }
        }
        return any;
    }

    /** What the reader typed last: kept here or in the file. */
    public synchronized WordDict.Entry find(OwnTranslations own, String word, String lang) throws IOException {
        Typed typed = kept.get(key(word, lang));
        if (typed == null) return own.find(word, lang);
        return new WordDict.Entry(WordActions.line(typed.word), List.of(new WordDict.Sense("", "", typed.translation)));
    }

    public synchronized void remove(OwnTranslations own, String word, String lang) throws IOException {
        own.remove(word, lang);
        kept.remove(key(word, lang));
    }
}
