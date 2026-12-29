package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.AnkiResult;
import io.github.bsamsonov.listenreadkit.core.Words;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;
import static io.github.bsamsonov.listenreadkit.ui.CardSending.Notice.CARD;
import static io.github.bsamsonov.listenreadkit.ui.CardSending.Notice.NONE;
import static io.github.bsamsonov.listenreadkit.ui.CardSending.Notice.TOAST;

final class CardSendingTest {
    private static final Words TAPPED = Words.at("eyes", 0);

    public static void main(String[] args) {
        changeOfChoiceKeepsSavedButMakesTheSuccessSilent();
        refusedWordCanBeSentAgainAndASavedOneCannot();
        replacingTheTranslationMakesTheSuccessSilent();
        onlyTheLastAnswerForTheSameHeadwordIsTold();
        lateRefusalOfAnotherCardIsToldAwayFromIt();
        permissionIsConsumedEvenAfterRefusalOrAnotherCard();
        System.out.println("CardSendingTest: OK");
    }

    private static void changeOfChoiceKeepsSavedButMakesTheSuccessSilent() {
        CardSending sending = new CardSending();
        sending.available(true);
        CardSending.Ticket ticket = sending.sent(TAPPED, 1, "eye");
        eq(false, sending.enabled(true, false, ""));
        sending.choiceChanged();
        eq(true, sending.hasSaved());
        eq(true, sending.enabled(true, false, ""));
        eq(new CardSending.Answer(NONE, true), sending.answered(ticket, TAPPED, 1, AnkiResult.ADDED));
        eq(new CardSending.Answer(CARD, true), sending.answered(ticket, TAPPED, 1, AnkiResult.FAILED));
    }

    private static void refusedWordCanBeSentAgainAndASavedOneCannot() {
        CardSending sending = new CardSending();
        sending.available(true);
        CardSending.Ticket ticket = sending.sent(TAPPED, 1, "eye");
        eq(new CardSending.Answer(CARD, true), sending.answered(ticket, TAPPED, 1, AnkiResult.FAILED));
        eq(false, sending.isSent());
        eq(true, sending.enabled(true, false, ""));
        ticket = sending.sent(TAPPED, 1, "eye");
        eq(new CardSending.Answer(CARD, true), sending.answered(ticket, TAPPED, 1, AnkiResult.ADDED));
        eq(true, sending.isSent());
        eq(false, sending.enabled(true, false, ""));
    }

    private static void replacingTheTranslationMakesTheSuccessSilent() {
        CardSending sending = new CardSending();
        CardSending.Ticket ticket = sending.sent(TAPPED, 1, "eye");
        sending.translationReplaced();
        eq(false, sending.hasSaved());
        eq(new CardSending.Answer(NONE, true), sending.answered(ticket, TAPPED, 1, AnkiResult.DUPLICATE));
        sending.sent(TAPPED, 1, "eye");
        sending.newCard();
        eq(false, sending.isSent());
        eq(false, sending.hasSaved());
    }

    private static void onlyTheLastAnswerForTheSameHeadwordIsTold() {
        CardSending sending = new CardSending();
        CardSending.Ticket first = sending.sent(TAPPED, 1, "eye");
        CardSending.Ticket second = sending.sent(TAPPED, 1, "eye");
        eq(new CardSending.Answer(NONE, false), sending.answered(first, TAPPED, 1, AnkiResult.FAILED));
        eq(new CardSending.Answer(CARD, true), sending.answered(second, TAPPED, 1, AnkiResult.ADDED));
        sending.sent(TAPPED, 1, "eyes");
        eq(new CardSending.Answer(TOAST, false), sending.answered(second, TAPPED, 1, AnkiResult.FAILED));
    }

    private static void lateRefusalOfAnotherCardIsToldAwayFromIt() {
        CardSending sending = new CardSending();
        CardSending.Ticket ticket = sending.sent(TAPPED, 1, "eye");
        eq(new CardSending.Answer(TOAST, false), sending.answered(ticket, TAPPED, 2, AnkiResult.FAILED));
        eq(new CardSending.Answer(TOAST, false), sending.answered(ticket, null, 1, AnkiResult.FAILED));
        eq(new CardSending.Answer(NONE, false), sending.answered(ticket, TAPPED, 2, AnkiResult.ADDED));
    }

    private static void permissionIsConsumedEvenAfterRefusalOrAnotherCard() {
        CardSending sending = new CardSending();
        eq(false, sending.permissionAnswered(1));
        eq(true, sending.awaitPermission(1));
        eq(false, sending.awaitPermission(1));
        eq(true, sending.permissionAnswered(1));
        eq(false, sending.permissionAnswered(1));
        eq(true, sending.awaitPermission(2));
        eq(false, sending.permissionAnswered(3));
        eq(true, sending.awaitPermission(3));
        eq(false, sending.awaitPermission(4));   // the question is still on the screen, another card waits for it
        eq(true, sending.permissionAnswered(4));
    }
}
