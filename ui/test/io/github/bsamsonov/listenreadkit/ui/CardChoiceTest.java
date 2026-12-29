package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.Card;
import io.github.bsamsonov.listenreadkit.core.TranslationEdit;
import io.github.bsamsonov.listenreadkit.core.WordDict;
import io.github.bsamsonov.listenreadkit.core.Words;

import java.util.List;
import java.util.Set;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class CardChoiceTest {
    private static final WordDict.Sense FIRST = new WordDict.Sense("noun", "", "кобальт");
    private static final WordDict.Sense SECOND = new WordDict.Sense("noun", "", "синий цвет");
    private static final WordDict.Sense ONLINE = new WordDict.Sense("", "", "металл");
    private static final WordDict.Entry COBALT = new WordDict.Entry("cobalt", List.of(FIRST, SECOND));
    private static final WordDict.Entry SUPPLEMENT = new WordDict.Entry("cobalt", List.of(ONLINE));
    private static final String TRANSLATION = "Это синий цвет неба.";

    public static void main(String[] args) {
        oneHeadwordAtATime();
        formerAnswerLeavesTheOtherSenses();
        sentenceYieldsToTheReaderAndLeavesPhrasesAlone();
        unchosenPartsKeepTheTappedWord();
        fieldStartsFromTheChosenSensesOrFromTheTappedWord();
        System.out.println("CardChoiceTest: OK");
    }

    private static void oneHeadwordAtATime() {
        CardChoice choice = new CardChoice();
        choice.toggle(COBALT, SECOND);
        choice.tap(COBALT, FIRST);
        Card card = choice.card("cobalts", "The cobalt sky.", "Book", "ru");
        eq("cobalt", card.word);
        eq("синий цвет; кобальт", card.translation);
        eq("The cobalt sky.", card.example);
        eq("Book", card.source);
        eq("ru", card.lang);
        eq(false, choice.isCorrection(Set.of(FIRST)));
        choice.tap(COBALT, SECOND);
        eq(true, choice.isCorrection(Set.of(FIRST)));

        choice.tap(new WordDict.Entry("cobalt blue", List.of(ONLINE)), ONLINE);
        eq(false, choice.includes(FIRST));
        eq("cobalt blue", choice.card("cobalts", "", "", "ru").word);
    }

    private static void formerAnswerLeavesTheOtherSenses() {
        CardChoice choice = new CardChoice();
        choice.toggle(COBALT, FIRST);
        eq(false, choice.forget(SUPPLEMENT));
        choice.tap(SUPPLEMENT, ONLINE);
        eq(true, choice.forget(SUPPLEMENT));
        eq(false, choice.includes(ONLINE));
        eq(true, choice.includes(FIRST));
    }

    private static void sentenceYieldsToTheReaderAndLeavesPhrasesAlone() {
        CardChoice choice = new CardChoice();
        Words word = Words.at("cobalt", 0);
        Words phrase = Words.range("cobalt glass", 0, "cobalt glass".length());
        choice.tap(COBALT, FIRST);
        eq(null, choice.chooseHint(word, "ru", false, List.of(COBALT), TRANSLATION));
        choice.reset();
        choice.toggle(COBALT, FIRST);
        eq(null, choice.chooseHint(phrase, "ru", false, List.of(COBALT), TRANSLATION));
        eq(null, choice.chooseHint(word, "uk", false, List.of(COBALT), TRANSLATION));
        eq(null, choice.chooseHint(word, "ru", true, List.of(COBALT), TRANSLATION));
        eq(SECOND, choice.chooseHint(word, "ru", false, List.of(COBALT), TRANSLATION));
        eq(false, choice.includes(FIRST));
        eq(true, choice.keepsHint(SECOND));
        choice.tap(COBALT, FIRST);
        eq(false, choice.keepsHint(SECOND));
    }

    private static void unchosenPartsKeepTheTappedWord() {
        CardChoice choice = new CardChoice();
        choice.showParts(true);
        eq(true, choice.canEditRows(false));
        choice.tap(COBALT, FIRST);
        choice.tap(COBALT, FIRST);
        eq(true, choice.isEmpty());
        eq("blue cobalt", choice.card("blue\ncobalt", "", "", "ru").word);
        choice.reset();
        eq(false, choice.canEditRows(false));
    }

    private static void fieldStartsFromTheChosenSensesOrFromTheTappedWord() {
        CardChoice choice = new CardChoice();
        List<WordDict.Entry> dictionary = List.of(COBALT, new WordDict.Entry("cobalt blue", List.of(ONLINE)));
        choice.tap(COBALT, FIRST);
        TranslationEdit edit = choice.edit("cobalts", dictionary, List.of(), List.of());
        eq("cobalt", edit.word());
        eq("кобальт", edit.initial());
        choice.tap(COBALT, FIRST);
        edit = choice.edit("cobalts", dictionary, List.of(), List.of());
        eq("cobalts", edit.word());
        eq("", edit.initial());
    }
}
