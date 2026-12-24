package io.github.bsamsonov.listenreadkit.core;

import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class OnlineAnswersTest {
    public static void main(String[] args) {
        eq("shirtless", OnlineAnswers.question("Shirtless", "Shirtless men stood there."));
        eq("calorie-starved", OnlineAnswers.question("calorie-starved", "A calorie-starved boy."));
        eq("mech's", OnlineAnswers.question("mech\u2019s", "The mech\u2019s arm."));
        eq("shirtless", OnlineAnswers.question(" shirtless ", ""));
        // A name in its sentence, a number, a letter, a phrase, a string of junk.
        eq(null, OnlineAnswers.question("Avasarala", "He saw Avasarala there."));
        // The same letters before it, at the start of the sentence or in another word.
        eq(null, OnlineAnswers.question("Xyloria", "Xylorians greeted Xyloria."));
        eq(null, OnlineAnswers.question("Naomi", "\u201cNaomi,\u201d he said to Naomi."));
        eq("gor", OnlineAnswers.question("gor", "He saw Hogor there."));
        eq(null, OnlineAnswers.question("4th", "The 4th of July."));
        eq(null, OnlineAnswers.question("x", "An x."));
        eq(null, OnlineAnswers.question("two words", "The two words."));
        eq(null, OnlineAnswers.question("a".repeat(41), ""));

        eq("fire control", OnlineAnswers.phrase("fire\ncontrol,"));
        eq("Naomi's ship", OnlineAnswers.phrase("\u201cNaomi\u2019s  ship"));
        eq(null, OnlineAnswers.phrase("10 \u2014 20"));
        eq("learn C++", OnlineAnswers.phrase("(learn C++)."));   // a sign with a meaning is not a mark around the phrase
        eq("-5 degrees", OnlineAnswers.phrase("\u2014 -5 degrees\u2026"));
        eq("by 50%", OnlineAnswers.phrase("- by 50%, "));
        eq(400, OnlineAnswers.phrase("ab ".repeat(133) + "c").length());
        eq(null, OnlineAnswers.phrase("ab ".repeat(134)));

        OnlineAnswers answers = new OnlineAnswers();
        eq(null, answers.get("klicks", "ru"));
        answers.put("klicks", "ru", List.of("километры"));
        answers.put("nani", "ru", List.of());
        eq(List.of("километры"), answers.get("klicks", "ru"));
        eq(null, answers.get("klicks", "de"));
        eq(List.of(), answers.get("nani", "ru"));   // asked, and there is none
        eq(List.of(), answers.doubtful("nani", "ru"));
        answers.putDoubtful("whiny", "ru", List.of("плаксивый"));
        eq(List.of("плаксивый"), answers.doubtful("whiny", "ru"));
        eq(List.of(), answers.doubtful("whiny", "uk"));
        answers.putDoubtful("whiny", "ru", List.of());   // asked again
        eq(List.of(), answers.doubtful("whiny", "ru"));
        eq(null, answers.get("whiny", "ru"));   // no answer to rely on
        for (int i = 0; i < OnlineAnswers.CAPACITY - 1; i++) {
            answers.put("w" + i, "ru", List.of());
            answers.get("klicks", "ru");
        }
        eq(List.of("километры"), answers.get("klicks", "ru"));   // the longest unused goes first
        eq(null, answers.get("nani", "ru"));

        eq(false, OnlineAnswers.refused(200, "200", false));
        eq(false, OnlineAnswers.refused(200, null, false));
        eq(false, OnlineAnswers.refused(503, null, false));   // may be better in a minute
        eq(true, OnlineAnswers.refused(200, "403", false));
        eq(true, OnlineAnswers.refused(200, "429", false));
        eq(true, OnlineAnswers.refused(429, null, false));
        eq(true, OnlineAnswers.refused(200, "200", true));
        eq(false, answers.isPaused(-5));
        answers.pause(-5);
        eq(true, answers.isPaused(0));
        eq(true, answers.isPaused(OnlineAnswers.PAUSE_MS - 6));
        eq(false, answers.isPaused(OnlineAnswers.PAUSE_MS - 5));
        System.out.println("OnlineAnswersTest: ok");
    }
}
