package io.github.bsamsonov.listenreadkit.core;

import java.util.List;

final class AnkiFormatTest {
    public static void main(String[] args) {
        String sep = "\u001f";
        String word = "O'clock \"*_:\\ <&>";
        String fields = AnkiFormat.fields(new Card(word, "", "перевод & смысл", "one" + sep + "two", ""));
        check(fields.equals(String.join(sep, "O&#x27;clock &quot;*_:\\ &lt;&amp;&gt;", "",
                "перевод &amp; смысл", "one&#31;two", "")), "field order, escaping and empty fields");
        check(AnkiFormat.sameWord(fields, "o'CLOCK \"*_:\\ <&>"), "case-insensitive literal match");
        check(!AnkiFormat.sameWord(fields, "o'CLOCK \"ABC:\\ <&>"), "literal wildcard characters");
        check(!AnkiFormat.sameWord(fields, "перевод & смысл"), "only Word participates");
        check(AnkiFormat.sameWord("O&#39;clock" + sep, "o'clock"), "alternate apostrophe encoding");
        check(AnkiFormat.sameWord("O'clock" + sep, "o'clock"), "raw apostrophe");
        check(AnkiFormat.sameWord("&amp;lt;" + sep, "&LT;"), "entities are decoded once");
        check(!AnkiFormat.sameWord("&amp;lt;" + sep, "<"), "escaped entity text stays literal");
        check(AnkiFormat.sameWord("one&#31;two" + sep, "ONE" + sep + "TWO"), "embedded separator");
        changedType(sep);
        System.out.println("AnkiFormatTest: OK");
    }

    private static void changedType(String sep) {
        Card card = new Card("fox", "ipa", "t", "ex", "src");
        String own = String.join(sep, "Note", "Translation", "Word", "IPA", "Example", "Source", "");
        check(AnkiFormat.fields(card, own).equals(String.join(sep, "", "t", "fox", "ipa", "ex", "src", "")), "by name");
        check(AnkiFormat.fields(card, "Word" + sep + "IPA" + sep + "Translation" + sep + "Example") == null, "missing");
        check(AnkiFormat.fields(card, AnkiFormat.FIELD_NAMES.replace("Word", "Front")) == null, "renamed");
        check(AnkiFormat.wordField(own) == 2, "place of the word");
        check(AnkiFormat.sameWord(AnkiFormat.fields(card, own), 2, "FOX"), "the word in its field");
        check(!AnkiFormat.sameWord("fox", 2, "fox"), "no such field");

        String[] ours = {"EN -> RU", "RU -> EN"};
        for (boolean unfinished : new boolean[]{false, true}) {
            check(AnkiFormat.templates(List.of("RU -> EN", "Mine", "EN -> RU"), ours, unfinished)
                    == AnkiFormat.Templates.READY, "extra and reordered templates");
        }
        List<String> failed = List.of("Card 1", "Card 2");
        check(AnkiFormat.templates(failed, ours, true) == AnkiFormat.Templates.REWRITE, "failed creation");
        check(AnkiFormat.templates(failed, ours, false) == AnkiFormat.Templates.CHANGED, "renamed by the owner");
        check(AnkiFormat.templates(List.of("EN -> RU"), ours, true) == AnkiFormat.Templates.CHANGED, "one template");
        check(AnkiFormat.templates(List.of("EN -> RU", "a", "b"), ours, true) == AnkiFormat.Templates.CHANGED,
                "edited by the owner");
        String[] same = {"EN -> EN", "EN -> EN"};
        check(AnkiFormat.templates(List.of("EN -> EN"), same, false) == AnkiFormat.Templates.CHANGED, "one of two of a name");
        check(AnkiFormat.templates(List.of(same), same, false) == AnkiFormat.Templates.READY, "two of a name");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
