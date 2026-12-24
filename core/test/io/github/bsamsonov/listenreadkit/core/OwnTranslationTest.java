package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

final class OwnTranslationTest {
    public static void main(String[] args) throws IOException {
        text();
        saveable();
        saving();
        phraseOverLines();
        correctedAnswer();
        typedTextStays();
        System.out.println("OwnTranslationTest: OK");
    }

    private static void text() {
        eq("", WordActions.ownTranslation(null));
        eq("", WordActions.ownTranslation("  \n\t "));
        // As pasted from another app: line breaks, tabs, no-break spaces around
        eq("выкинуть из головы", WordActions.ownTranslation(" \u00a0выкинуть из головы\u00a0\n"));
        eq("раз два три четыре", WordActions.ownTranslation("раз\tдва\r\nтри\u2028четыре"));
        eq("", WordActions.ownTranslation("\u202f\u2007\u00a0"));   // nothing to see
    }

    /** A phrase over a line break is one word for the file and for Anki: the transfer must not add it again. */
    private static void phraseOverLines() throws IOException {
        Path file = Files.createTempFile("own-translation-test", ".tsv");
        try {
            Files.delete(file);
            WordsTsv words = new WordsTsv(file.toFile());
            Card card = new Card(WordActions.line("out of\nthe\u00a0blue"), "", "внезапно", "", "");
            words.add(card, LocalDate.of(2026, 12, 23));
            eq(card.word, words.read().cards().get(0).word);
            eq("out of the blue", card.word);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    /** A source answers with a straight apostrophe and single spaces; the reader's own translation has the spelling of the book. */
    private static void correctedAnswer() throws IOException {
        Path file = Files.createTempFile("own-translation-test", ".tsv");
        try {
            Files.delete(file);
            WordsTsv words = new WordsTsv(file.toFile());
            LocalDate date = LocalDate.of(2026, 12, 24);
            String selected = "Don\u2019t  give\n up", asked = OnlineAnswers.phrase(selected);
            words.add(new Card(asked, "", "не давай вверх", "", ""), date);
            eq(new WordsTsv.Saved(WordsTsv.Outcome.OTHER, "не давай вверх"),
                    words.add(new Card(WordActions.line(selected), "", "не сдавайся", "", ""), date));
            eq(1, words.read().cards().size());
            eq(true, AnkiFormat.sameWord(AnkiFormat.fields(new Card(asked, "", "не давай вверх", "", "")), WordActions.line(selected)));
            eq(true, AnkiFormat.sameWord(AnkiFormat.fields(new Card(WordActions.line(selected), "", "", "", "")), asked));
            eq(false, AnkiFormat.sameWord(AnkiFormat.fields(new Card("cant", "", "", "", "")), "can\u2019t"));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    /** An answer which comes late, or was asked for, does not take away what the reader has typed. */
    private static void typedTextStays() {
        eq(false, WordActions.canReplaceField("не сдавайся"));
        eq(true, WordActions.canReplaceField(""));
    }

    private static void saveable() {
        eq(false, WordActions.canSave(true, ""));
        eq(true, WordActions.canSave(true, "перевод"));
        eq(true, WordActions.canSave(false, ""));   // a single word goes to the file without a translation
        eq(true, WordActions.canSave(false, "перевод"));
    }

    private static void saving() throws IOException {
        Path directory = Files.createTempDirectory("own-translation-test");
        Path file = directory.resolve("words.tsv");
        try {
            WordsTsv words = new WordsTsv(file.toFile());
            LocalDate date = LocalDate.of(2026, 12, 23);
            Card phrase = new Card("out of the blue", "", WordActions.ownTranslation("ни с того ни с сего\n"),
                    "It came out of the blue.", "Book");
            eq(WordsTsv.Outcome.ADDED, words.add(phrase, date).outcome());
            eq(WordsTsv.Outcome.ADDED, words.add(new Card("gasogene", "", "", "A gasogene.", "Book"), date).outcome());
            // The word saved without a translation gets the one typed later
            eq(new WordsTsv.Saved(WordsTsv.Outcome.FILLED, "сифон"),
                    words.add(new Card("Gasogene", "", "сифон", "Another.", "Other"), date));
            eq(WordsTsv.Outcome.SAME, words.add(phrase, date).outcome());
            eq(new WordsTsv.Saved(WordsTsv.Outcome.OTHER, "ни с того ни с сего"),
                    words.add(new Card("Out of the blue", "", "внезапно", "", ""), date));
            List<Card> cards = words.read().cards();
            eq(2, cards.size());
            eq("out of the blue", cards.get(0).word);
            eq("ни с того ни с сего", cards.get(0).translation);
            eq("It came out of the blue.", cards.get(0).example);
            eq("gasogene", cards.get(1).word);
            eq("сифон", cards.get(1).translation);
            eq(new WordActions.Counts(2, 0, 0, false), WordActions.transfer(words.read(), card -> AnkiResult.ADDED));
        } finally {
            Files.deleteIfExists(file);
            Files.delete(directory);
        }
    }

    private static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("expected <" + expected + ">, got <" + actual + ">");
    }
}
