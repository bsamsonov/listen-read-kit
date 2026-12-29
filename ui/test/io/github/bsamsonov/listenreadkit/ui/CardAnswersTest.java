package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.WordDict;
import io.github.bsamsonov.listenreadkit.core.Words;

import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;
import static io.github.bsamsonov.listenreadkit.ui.CardAnswers.Supplement.ABOVE;
import static io.github.bsamsonov.listenreadkit.ui.CardAnswers.Supplement.DROP;
import static io.github.bsamsonov.listenreadkit.ui.CardAnswers.Supplement.KEEP;
import static io.github.bsamsonov.listenreadkit.ui.CardAnswers.Supplement.REPLACE;

final class CardAnswersTest {
    private static final Words WORD = Words.at("cobalt", 0);
    private static final TranslationSource.Result RESULT = new TranslationSource.Result(
            new WordDict.Entry("cobalt", List.of(new WordDict.Sense("", "", "кобальт"))), null);
    private static final TranslationSource.Result EMPTY = new TranslationSource.Result(
            new WordDict.Entry("cobalt", List.of()), null);

    public static void main(String[] args) {
        new CardAnswersTest().ticketsExpireWithTheirCardOrLanguage();
        new CardAnswersTest().synchronousAndUnavailableLookups();
        new CardAnswersTest().lookupIsForgottenAfterAnswering();
        new CardAnswersTest().buttonCancelsOnlyForAnAnswerWithSenses();
        new CardAnswersTest().buttonStandsAboveEntriesOrLeavesTheEdit();
        new CardAnswersTest().dictionaryTakesTheKeptAnswerOnce();
        System.out.println("CardAnswersTest: OK");
    }

    private Words words = WORD;
    private String lang = "ru";
    private boolean open = true;
    private int cancels;
    private final CardAnswers answers = new CardAnswers(() -> words, () -> lang, () -> open);

    private TranslationSource.Lookup lookup() { return new TranslationSource.Lookup(() -> cancels++, "Looking online"); }

    private void ticketsExpireWithTheirCardOrLanguage() {
        CardAnswers.Ticket opening = answers.newCard(WORD);
        CardAnswers.Ticket layout = answers.card();
        CardAnswers.Ticket button = answers.askTranslation(WORD);
        eq(true, answers.current(opening));
        eq(true, answers.current(button));
        open = false;
        eq(false, answers.current(button));
        open = true;
        eq(false, answers.changeLanguage(null, () -> eq("unanswered", "closed")));
        eq(false, answers.changeLanguage("ru", () -> eq("same language", "closed")));
        CardAnswers.Ticket beforeClose = button;
        answers.closeTranslation(() -> eq(false, answers.current(beforeClose)));
        eq(false, answers.current(button));
        button = answers.askTranslation(WORD);
        lang = "uk";
        eq(false, answers.current(button));
        eq(true, answers.current(opening));
        button = answers.askTranslation(WORD);
        eq(true, answers.current(button));

        CardAnswers.Ticket deletion = answers.newCard(WORD);
        eq(false, answers.current(opening));
        eq(false, answers.current(layout));
        eq(false, answers.current(button));
        eq(true, answers.current(deletion));
        words = null;
        eq(false, answers.current(deletion));
    }

    private void synchronousAndUnavailableLookups() {
        CardAnswers.Ticket sync = answers.askLookup(WORD);
        eq(true, answers.lookupAnswered(sync, false));
        eq(false, answers.lookupStarted(sync, lookup()));
        answers.cancelLookup();
        eq(0, cancels);

        CardAnswers.Ticket unavailable = answers.askLookup(WORD);
        eq(true, answers.lookupStarted(unavailable, null));
        eq(false, answers.lookupAnswered(unavailable, false));
        eq(true, answers.canEdit());
    }

    private void lookupIsForgottenAfterAnswering() {
        CardAnswers.Ticket ticket = answers.askLookup(WORD);
        eq(true, answers.lookupStarted(ticket, lookup()));
        eq(false, answers.canEdit());
        eq(false, answers.lookupAnswered(ticket, true));
        eq(true, answers.lookupAnswered(ticket, false));
        eq(false, answers.lookupAnswered(ticket, false));
        eq(true, answers.canEdit());
        answers.cancelLookup();
        eq(0, cancels);
    }

    private void buttonCancelsOnlyForAnAnswerWithSenses() {
        CardAnswers.Ticket expired = answers.askTranslation(WORD);
        answers.closeTranslation(() -> {});
        CardAnswers.Ticket button = answers.askTranslation(WORD);
        CardAnswers.Ticket automatic = answers.askLookup(WORD);
        answers.lookupStarted(automatic, new TranslationSource.Lookup(() -> {
            eq(false, answers.current(automatic));   // a late callback during cancel already has no place
            cancels++;
        }, "Looking online"));
        eq(DROP, answers.placeSupplement(expired, RESULT, () -> false, () -> false, () -> ""));
        eq(DROP, answers.placeSupplement(button, null, () -> false, () -> false, () -> ""));
        eq(DROP, answers.placeSupplement(button, EMPTY, () -> false, () -> false, () -> ""));
        eq(0, cancels);
        eq(true, answers.current(automatic));
        eq(DROP, answers.placeSupplement(button, RESULT, () -> false, () -> true, () -> "my translation"));
        eq(1, cancels);   // typing keeps the field, but the automatic lookup must stop
        eq(false, answers.lookupAnswered(automatic, false));
        answers.cancelLookup();
        eq(1, cancels);
    }

    private void buttonStandsAboveEntriesOrLeavesTheEdit() {
        CardAnswers.Ticket button = answers.askTranslation(WORD);
        eq(ABOVE, answers.placeSupplement(button, RESULT, () -> true, () -> false, () -> ""));
        eq(DROP, answers.placeSupplement(button, RESULT, () -> true, () -> true, () -> ""));
        eq(REPLACE, answers.placeSupplement(button, RESULT, () -> false, () -> true, () -> ""));
        eq(REPLACE, answers.placeSupplement(button, RESULT, () -> false, () -> false, () -> ""));
    }

    private void dictionaryTakesTheKeptAnswerOnce() {
        answers.newCard(WORD);
        CardAnswers.Ticket button = answers.askTranslation(WORD);
        answers.awaitDictionary();
        eq(true, answers.waitingForDictionary());
        eq(false, answers.canEdit());
        eq(KEEP, answers.placeSupplement(button, RESULT, () -> true, () -> true, () -> "my translation"));
        eq(RESULT, answers.dictionaryShown());
        eq(false, answers.waitingForDictionary());
        eq(null, answers.dictionaryShown());
        answers.restoreSupplement(RESULT);
        eq(RESULT, answers.dictionaryShown());

        answers.awaitDictionary();
        eq(KEEP, answers.placeSupplement(button, RESULT, () -> false, () -> false, () -> ""));
        answers.newCard(Words.at("iron", 0));
        answers.awaitDictionary();
        eq(null, answers.dictionaryShown());

        CardAnswers.Ticket translated = answers.askTranslation(WORD);
        answers.awaitDictionary();
        eq(KEEP, answers.placeSupplement(translated, RESULT, () -> false, () -> false, () -> ""));
        eq(true, answers.changeLanguage("uk", () -> {
            eq(false, answers.current(translated));
            eq("ru", lang);
        }));
        eq(null, answers.dictionaryShown());
    }
}
