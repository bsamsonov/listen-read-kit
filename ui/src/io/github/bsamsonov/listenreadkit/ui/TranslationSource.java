package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.OnlineAnswers;
import io.github.bsamsonov.listenreadkit.core.WordDict;

import java.util.function.Consumer;

/**
 * Optional translation extension, owned by one activity's WordCard. All calls, cancellation actions and
 * callbacks run on the main thread. Implementations do blocking work on their own workers.
 */
public interface TranslationSource {
    enum Kind { WORD, PHRASE, SENTENCE }

    /** The requested text, its full containing sentence and the dictionary's target language code. */
    record Request(String text, String sentence, String lang, Kind kind) {
        /**
         * What may be sent to an online service without a tap of the reader: a word in small letters or a phrase, without the
         * sentence. Null if nothing should be sent: a name inside a sentence, a number, a text which is too long, a sentence.
         */
        public String onlineText() {
            return switch (kind) {
                case WORD -> OnlineAnswers.question(text, sentence);
                case PHRASE -> OnlineAnswers.phrase(text);
                case SENTENCE -> null;
            };
        }
    }

    /**
     * An entry with its senses in display order and a localized attribution (null to omit the label). {@code doubtful}: nobody
     * has checked the translations, so the card chooses none of them and still calls the word unknown.
     */
    record Result(WordDict.Entry entry, CharSequence attribution, boolean doubtful) {
        /** Translations to rely on: the card chooses the first one. */
        public Result(WordDict.Entry entry, CharSequence attribution) { this(entry, attribution, false); }
    }

    /** A cancellable lookup and its localized loading message, which may be null for a completed lookup. */
    record Lookup(Runnable cancel, CharSequence loadingMessage) {}

    /**
     * An automatic lookup after an offline miss. Return null if unavailable, without invoking done.
     * Otherwise deliver one result (null, a null entry or no senses on failure). A cached result may be
     * delivered inside this call; other results arrive asynchronously. The cancel action is non-null,
     * idempotent and must suppress callbacks after cancellation.
     */
    Lookup lookup(Request request, Consumer<Result> done);

    /**
     * Handle a translation button. Return false to let the card open the external translator, without
     * invoking callbacks. If handled, openExternal can be invoked as a fallback (including synchronously).
     * Supplement supplies selectable senses for a word or phrase, sentenceHint a complete sentence
     * translation for sense selection. Null or empty results have no effect. Suppress callbacks after
     * dismissal, replacement or cancellation of the request, except for the intentional external fallback
     * that closes its own UI. The card also ignores results for stale cards.
     */
    boolean translate(Request request, Runnable openExternal, Consumer<Result> supplement,
                      Consumer<String> sentenceHint);

    /** Forwarded from the host activity; resume any visible translation UI as appropriate. */
    default void onStart() {}

    /** Forwarded when the activity stops; release any UI-related service bindings. */
    default void onStop() {}

    /**
     * Dismiss translation UI and cancel its requests when a card is closed, replaced, changes language
     * or its activity is destroyed. May be called repeatedly; the source can be used again afterwards.
     * The card cancels automatic lookups separately through the returned cancel action.
     */
    default void close() {}

    /** The activity of the card is destroyed: release what the source holds. No calls follow. */
    default void destroy() {}
}
