package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.AnkiButton;
import io.github.bsamsonov.listenreadkit.core.AnkiResult;
import io.github.bsamsonov.listenreadkit.core.WordActions;
import io.github.bsamsonov.listenreadkit.core.Words;

/** What has been sent to AnkiDroid and what is still waiting for it. */
final class CardSending {
    enum Notice { CARD, TOAST, NONE }

    record Ticket(Words words, int cardId, int turn, String word) {}

    record Answer(Notice notice, boolean refreshButton) {}

    private final AnkiButton toAnki = new AnkiButton();
    /** The word has been saved; a late translation must not replace the card. */
    private boolean saved;
    private int saving;
    private String savingWord;
    /** The card whose word waits for the answer; 0 if none does. */
    private int waiting;

    void newCard() {
        toAnki.changed();
        saved = false;
    }

    void translationReplaced() { saved = false; }

    void choiceChanged() { toAnki.changed(); }

    boolean hasSaved() { return saved; }

    boolean isSent() { return toAnki.isSent(); }

    void available(boolean yes) { toAnki.available(yes); }

    boolean visible() { return toAnki.visible(); }

    boolean enabled(boolean chosen, boolean edited, String own) { return toAnki.enabled(chosen, edited, own); }

    Ticket sent(Words words, int cardId, String word) {
        saved = true;
        savingWord = word;
        toAnki.sent();
        return new Ticket(words, cardId, ++saving, word);
    }

    Answer answered(Ticket ticket, Words words, int cardId, AnkiResult result) {
        boolean sameCard = ticket.words() == words && ticket.cardId() == cardId;
        // The next word is on the card now. The refused one is kept nowhere, so the reader is told all the same.
        if (!sameCard || saving != ticket.turn()) {
            boolean sentAgain = sameCard && ticket.word().equals(savingWord);   // that answer is told
            return new Answer(AnkiButton.refused(result) && !sentAgain ? Notice.TOAST : Notice.NONE, false);
        }
        boolean changed = !saved || !toAnki.isSent();
        toAnki.answered(result);
        return new Answer(WordActions.tells(result, changed) ? Notice.CARD : Notice.NONE, true);
    }

    boolean awaitPermission(int cardId) {
        // Android answers a second request at once, as refused, while the first is still on the screen.
        boolean asked = waiting != 0;
        waiting = cardId;
        return !asked;
    }

    boolean permissionAnswered(int cardId) {
        boolean same = waiting != 0 && waiting == cardId;   // the host may use the same code for its own request
        waiting = 0;
        return same;
    }
}
