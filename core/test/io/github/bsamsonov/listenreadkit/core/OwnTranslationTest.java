package io.github.bsamsonov.listenreadkit.core;

import java.util.Objects;

final class OwnTranslationTest {
    public static void main(String[] args) {
        text();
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
    private static void phraseOverLines() {
        Card card = new Card(WordActions.line("out of\nthe\u00a0blue"), "", "внезапно", "", "");
        eq("out of the blue", card.word);
    }

    /** A source answers with a straight apostrophe and single spaces; the reader's own translation has the spelling of the book. */
    private static void correctedAnswer() {
        String selected = "Don\u2019t  give\n up", asked = OnlineAnswers.phrase(selected);
        eq(true, AnkiFormat.sameWord(AnkiFormat.fields(new Card(asked, "", "не давай вверх", "", "")), WordActions.line(selected)));
        eq(true, AnkiFormat.sameWord(AnkiFormat.fields(new Card(WordActions.line(selected), "", "", "", "")), asked));
        eq(false, AnkiFormat.sameWord(AnkiFormat.fields(new Card("cant", "", "", "", "")), "can\u2019t"));
    }

    /** An answer which comes late, or was asked for, does not take away what the reader has typed. */
    private static void typedTextStays() {
        eq(false, WordActions.canReplaceField("не сдавайся"));
        eq(true, WordActions.canReplaceField(""));
    }

    private static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("expected <" + expected + ">, got <" + actual + ">");
    }
}
