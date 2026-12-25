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
    /** Text the reader typed, or, when an edit was cancelled, the {@code record} which is to be in the file again, null for none. */
    private record Kept(String word, String lang, String text, Edit edit, boolean restores, String record) {
        /** The comparison of the file: with another one an older text could come back over a newer. */
        boolean is(String otherWord, String otherLang) {
            return Objects.equals(lang, otherLang) && WordActions.key(word).equalsIgnoreCase(WordActions.key(otherWord));
        }

        WordDict.Entry entry() {
            return restores ? OwnTranslations.entry(record, word, lang)
                    : new WordDict.Entry(WordActions.line(word), List.of(new WordDict.Sense("", "", text)));
        }
    }

    /** One edit of a translation, which may be written several times and then cancelled. */
    public static final class Edit {
        private String word, lang;
        /** The text that was kept for the word when the edit was first written. */
        private Kept keptBefore;
        /** What was in the file; unknown until the file could be read, and then the edit is not in it. */
        private String recordBefore;
        private boolean read;

        private void begin(String word, String lang, Kept kept) {
            this.word = word;
            this.lang = lang;
            // Rows which are to be in the file again are what the reader has, whatever is there now
            read = kept != null && kept.restores;
            recordBefore = read ? kept.record : null;
            keptBefore = read ? null : kept;
        }

        private void read(OwnTranslations own) throws IOException {
            if (read) return;
            recordBefore = own.record(word, lang);
            read = true;
        }
    }

    /** {@code changed}: the file is not as it was; {@code replaced}: an earlier translation was replaced. */
    public record Stored(boolean changed, boolean replaced) {}

    private final List<Kept> kept = new ArrayList<>();
    /** The last edit of each word, as long as nobody has changed the word after it. */
    private final List<Edit> last = new ArrayList<>();

    /** As {@link OwnTranslations#put}; what could not be written is kept. */
    public Stored put(OwnTranslations own, String word, String lang, String translation, LocalDate changed) throws IOException {
        return put(own, word, lang, translation, changed, new Edit());
    }

    /** With the {@code edit} the translation belongs to, for {@link #cancel}. */
    public synchronized Stored put(OwnTranslations own, String word, String lang, String translation, LocalDate changed, Edit edit)
            throws IOException {
        // Also when another card has changed the word since: cancelling goes back to that change
        if (!last.contains(edit)) edit.begin(word, lang, kept(word, lang));
        Kept typed = new Kept(word, lang, WordActions.ownTranslation(translation), edit, false, null);
        try {
            Stored stored = store(own, typed, changed);
            forget(word, lang);
            last.add(edit);
            return stored;
        } catch (IOException | RuntimeException e) {
            if (!typed.text.isEmpty()) {
                forget(word, lang);
                last.add(edit);
                kept.add(typed);
            }
            throw e;
        }
    }

    private Kept kept(String word, String lang) {
        for (Kept k : kept) if (k.is(word, lang)) return k;
        return null;
    }

    private void forget(String word, String lang) {
        kept.removeIf(k -> k.is(word, lang));
        Kept same = new Kept(word, lang, null, null, false, null);
        last.removeIf(e -> same.is(e.word, e.lang));
    }

    private static Stored store(OwnTranslations own, Kept k, LocalDate changed) throws IOException {
        if (k.restores) return new Stored(own.restore(k.word, k.lang, k.record), false);
        k.edit.read(own);
        boolean known = own.find(k.word, k.lang) != null;
        boolean replaced = own.put(k.word, k.lang, k.text, changed);
        return new Stored(replaced || !known, replaced);
    }

    /**
     * The word becomes what it was before the first {@link #put} of the edit, in the file and among what is kept. If it cannot be
     * written, that waits as a typed text does. A later change of the word, by another card, stays. Returns whether the file has changed.
     */
    public synchronized boolean cancel(OwnTranslations own, Edit edit) throws IOException {
        if (!last.contains(edit)) return false;
        forget(edit.word, edit.lang);
        Kept before = edit.keptBefore;
        try {
            return edit.read && own.restore(edit.word, edit.lang, edit.recordBefore);
        } catch (IOException | RuntimeException e) {
            if (before == null) before = new Kept(edit.word, edit.lang, null, null, true, edit.recordBefore);
            throw e;
        } finally {
            if (before != null) {
                kept.add(before);
                if (before.edit != null) last.add(before.edit);   // its card may be open still
            }
        }
    }

    /** Writes what is kept, if that is possible now. Returns whether the file has changed. */
    public synchronized boolean retry(OwnTranslations own, LocalDate changed) {
        boolean any = false;
        for (Iterator<Kept> i = kept.iterator(); i.hasNext(); ) {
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
        Kept k = kept(word, lang);
        return k == null ? own.find(word, lang) : k.entry();
    }

    public synchronized void remove(OwnTranslations own, String word, String lang) throws IOException {
        own.remove(word, lang);
        forget(word, lang);
    }
}
