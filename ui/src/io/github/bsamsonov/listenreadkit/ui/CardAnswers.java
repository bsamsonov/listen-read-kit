package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.WordActions;
import io.github.bsamsonov.listenreadkit.core.Words;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** The questions of an open card, and which of their answers still belong to it. */
final class CardAnswers {
    private enum Question { CARD, DICTIONARY, LOOKUP, TRANSLATION }

    record Ticket(Question question, int cardId, int questionId, Words words, String lang) {}

    enum Supplement { KEEP, ABOVE, REPLACE, DROP }

    private final Supplier<Words> words;
    private final Supplier<String> lang;
    private final BooleanSupplier open;
    private int cardId, lookupId, translationId;
    private TranslationSource.Lookup lookup;
    private boolean dictionaryPending;
    private TranslationSource.Result pendingSupplement;

    CardAnswers(Supplier<Words> words, Supplier<String> lang, BooleanSupplier open) {
        this.words = words;
        this.lang = lang;
        this.open = open;
    }

    /** The identity used for sends and permission requests, including after a deletion of the same word. */
    int cardId() { return cardId; }

    Ticket newCard(Words w) { return new Ticket(Question.DICTIONARY, ++cardId, 0, w, null); }

    Ticket card() { return new Ticket(Question.CARD, cardId, 0, null, null); }

    Ticket askLookup(Words w) { return new Ticket(Question.LOOKUP, cardId, ++lookupId, w, lang.get()); }

    Ticket askTranslation(Words w) { return new Ticket(Question.TRANSLATION, cardId, translationId, w, lang.get()); }

    boolean current(Ticket ticket) {
        if (ticket.cardId() != cardId) return false;
        return switch (ticket.question()) {
            case CARD -> true;
            case DICTIONARY -> ticket.words() == words.get();
            case LOOKUP -> ticket.questionId() == lookupId && ticket.words() == words.get() && ticket.lang().equals(lang.get());
            case TRANSLATION -> open.getAsBoolean() && ticket.questionId() == translationId
                    && ticket.words() == words.get() && ticket.lang().equals(lang.get());
        };
    }

    void awaitDictionary() {
        dictionaryPending = true;
        forgetSupplement();
    }

    boolean waitingForDictionary() { return dictionaryPending; }

    boolean canEdit() { return !dictionaryPending && lookup == null; }

    TranslationSource.Result dictionaryShown() {
        dictionaryPending = false;
        TranslationSource.Result supplement = pendingSupplement;
        pendingSupplement = null;
        return supplement;
    }

    boolean changeLanguage(String answered, Runnable closeSource) {
        if (answered == null || answered.equals(lang.get())) return false;
        closeTranslation(closeSource);
        forgetSupplement();
        return true;
    }

    void forgetSupplement() { pendingSupplement = null; }

    void restoreSupplement(TranslationSource.Result shown) { pendingSupplement = shown; }

    void closeTranslation(Runnable closeSource) {
        translationId++;
        closeSource.run();
    }

    boolean lookupAnswered(Ticket ticket, boolean saved) {
        if (!current(ticket) || saved) return false;
        lookupId++;
        lookup = null;
        return true;
    }

    boolean lookupStarted(Ticket ticket, TranslationSource.Lookup started) {
        if (ticket.questionId() != lookupId) return false;   // a cached answer may already have arrived
        if (started == null) lookupId++;
        else lookup = started;
        return true;
    }

    void cancelLookup() {
        lookupId++;
        TranslationSource.Lookup previous = lookup;
        lookup = null;
        if (previous != null) previous.cancel().run();
    }

    static boolean hasEntry(TranslationSource.Result result) {
        return result != null && result.entry() != null && !result.entry().senses.isEmpty();
    }

    /** The reader explicitly requested this translation, so the word can be saved again with it. */
    Supplement placeSupplement(Ticket ticket, TranslationSource.Result result,
            BooleanSupplier hasEntries, BooleanSupplier typing, Supplier<String> ownText) {
        if (!current(ticket) || !hasEntry(result)) return Supplement.DROP;
        cancelLookup();
        // The dictionary may still be loading when the source answers; its entries keep the first choice.
        if (dictionaryPending) {
            pendingSupplement = result;
            return Supplement.KEEP;
        }
        if (hasEntries.getAsBoolean()) return typing.getAsBoolean() ? Supplement.DROP : Supplement.ABOVE;
        return WordActions.canReplaceField(ownText.get()) ? Supplement.REPLACE : Supplement.DROP;
    }
}
