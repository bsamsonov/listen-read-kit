package io.github.bsamsonov.listenreadkit.core;

import java.util.List;

public final class WordsTest {
    private static int failures;

    private static void names() {
        check("true", name("We met Unwin.", "Unwin"));
        check("true", name("It was Unwin’s.", "Unwin"));
        check("true", name("I saw Mr. Unwin.", "Unwin"));
        check("false", name("Unhappy, he left.", "Unhappy"));
        check("false", name("He left. Unhappy, she stayed.", "Unhappy"));
        check("false", name("He left.\nUnhappy was she", "Unhappy"));
        check("false", name("He said, “Unhappy people!”", "Unhappy"));
        check("false", name("He said, \"Unhappy people!\"", "Unhappy"));
        check("false", name("He said,\u00a0\"Unhappy people!\"", "Unhappy"));
        check("false", name("— Unhappy? she asked.", "Unhappy"));
        check("false", name("He was UNHAPPY.", "UNHAPPY"));
        check("false", name("He was unhappy.", "unhappy"));
    }

    private static String name(String text, String word) {
        return String.valueOf(Words.next(text, text.indexOf(word)).isName());
    }

    private static void ranges() {
        for (int[] bad : new int[][]{{-1, 2}, {0, 6}, {3, 2}, {6, 6}}) {
            try {
                Words.range("a cat", bad[0], bad[1]);
                throw new AssertionError("accepted " + bad[0] + " " + bad[1]);
            } catch (IndexOutOfBoundsException expected) {
                // the offsets are outside the text
            }
        }
        check("false", String.valueOf(Words.range("a  cat", 2, 2).isPhrase()));
    }

    public static void main(String[] args) {
        String s = "He gave up. “Mr. Baker didn’t look well-fed,” she said - again.  ";
        names();
        ranges();
        check("He", word(s, 0));
        check("He", word(s, 2));                         // right after the word
        check("gave", word(s, 3));
        check("up", word(s, s.indexOf("up") + 2));
        check("didn’t", word(s, s.indexOf("didn") + 4));
        check("well-fed", word(s, s.indexOf("fed")));
        check("null", word(s, s.indexOf(" - ") + 2));    // a dash is not a word
        check("null", word(s, s.length()));
        check("null", word("", 0));
        // Letters with their accents apart
        String apart = "a nai\u0308ve cafe\u0301’s e\u0301-mail \u0301 -\u0301b";
        for (int at = 2; at <= 8; at++) check("nai\u0308ve", word(apart, at));
        check("cafe\u0301’s", word(apart, apart.indexOf("caf")));
        check("cafe\u0301’s", heard(apart, apart.indexOf("’s") + 1));
        check("e\u0301-mail", word(apart, apart.indexOf("mail")));
        check("mail", heard(apart, apart.indexOf("mail")));
        check("null", word(apart, apart.indexOf(" \u0301 ") + 2));   // a mark alone
        check("b", word(apart, apart.length()));

        check("gave", heard(s, 3));                      // the start of a word
        check("gave", heard(s, 5));                      // inside it: the whole word
        check("Mr", heard(s, s.indexOf("“") ));          // a quote before the word: the next word
        check("well", heard(s, s.indexOf("well-fed")));  // the map splits at a hyphen
        check("fed", heard(s, s.indexOf("fed")));
        check("fed", heard(s, s.indexOf("-fed")));       // on the hyphen itself: the word after it
        check("didn’t", heard(s, s.indexOf("didn") + 2));
        check("null", heard(s, s.length()));
        check("null", heard(s, -1));
        check("null", heard("...", 0));

        check("He gave up.", sentence(s, 3));
        check("“Mr. Baker didn’t look well-fed,” she said - again.", sentence(s, s.indexOf("look")));
        check("no marks at all", sentence("no marks at all", 4));
        check("One two", sentence(" One two", 1));

        List<String> e = Words.at(s, 3).expressions();
        check("true", String.valueOf(e.contains("give up") && e.contains("gave up") && e.contains("he gave up")));
        check("false", String.valueOf(e.toString().contains("mr")));
        check("false", String.valueOf(Words.at("It was unheard of.", 8).expressions().contains("hear of")));
        check("[]", Words.at("Yes, sir, no", 5).expressions().toString());
        List<String> middle = Words.at("a b cat d e", 4).expressions();
        check("a b cat", middle.get(0));
        check("true", String.valueOf(middle.contains("b cat d") && middle.contains("cat d e") && middle.contains("b cat")
                && middle.contains("cat d") && !middle.contains("a b") && !middle.contains("d e")));

        Words the = Words.at("so the cat saw the dog", 15);
        check("19", String.valueOf(the.in("So, the cat saw... the dog.").start));
        check("0", String.valueOf(the.in("The dog").start));
        check("null", String.valueOf(the.in("then other words")));
        check("null", String.valueOf(the.in("")));
        // A live phrase is corrected: the word of the card moves with the text, another word at its old place is not it.
        Words cat = Words.at("the cat sat", 5);
        check("2", String.valueOf(cat.in("a cat sat").start));
        check("null", String.valueOf(cat.in("the car sat")));
        // A repeated word: the occurrence with the same neighbours, not the nearest one.
        Words that = Words.at("he said that that was enough", 15);
        check("17", String.valueOf(that.in("he had said that that was enough").start));
        check("21", String.valueOf(that.in("he had said that that was enough").end));
        // The recognizer swaps a straight apostrophe for a typographic one.
        check("0", String.valueOf(Words.at("don't", 1).in("don\u2019t go").start));

        check("dog", Words.next("so - the dog", 8).word());
        check("well-fed", Words.next("a well-fed cat", 7).word());
        check("null", String.valueOf(Words.next("a - ", 1)));

        // A selection of several words.
        Words gaveUp = range(s, "gave", "up");
        check("gave up", gaveUp.word());
        check("true", String.valueOf(gaveUp.isPhrase()));
        check("false", String.valueOf(Words.at(s, 3).isPhrase()));
        check("false", String.valueOf(range(s, "gave", "gave").isPhrase()));
        check("false", String.valueOf(range(s, "well", "fed").isPhrase()));    // a hyphenated word is one word
        check("gave up", gaveUp.expressions().get(0));
        check("true", String.valueOf(gaveUp.expressions().contains("give up")));
        check("false", String.valueOf(gaveUp.expressions().contains("gave")));
        check("[mr. baker]", range(s, "Mr", "Baker").expressions().toString());
        check("He gave up.", sentenceOf(gaveUp));
        check("“Mr. Baker didn’t look well-fed,” she said - again.", sentenceOf(range(s, "Mr", "didn’t")));
        check("He gave up. “Mr. Baker didn’t look well-fed,” she said - again.", sentenceOf(range(s, "up", "Mr")));
        check("the farm", range("Mr. Jones, of The\u00a0Farm.", "The", "Farm").expressions().get(0));

        check("true", String.valueOf(Words.canTranslate("en-US", "hello")));
        check("true", String.valueOf(Words.canTranslate("EN-gb", "123")));
        check("false", String.valueOf(Words.canTranslate("de-DE", "Haus")));
        check("false", String.valueOf(Words.canTranslate("es-ES", "hola")));
        check("true", String.valueOf(Words.canTranslate("", "café")));
        check("false", String.valueOf(Words.canTranslate("", "привет")));

        if (failures > 0) { System.out.println("WordsTest: " + failures + " FAILED"); System.exit(1); }
        System.out.println("WordsTest: OK");
    }

    /** From the start of the first occurrence of one word to the end of the first occurrence of the other. */
    private static Words range(String s, String first, String last) {
        return Words.range(s, s.indexOf(first), s.indexOf(last) + last.length());
    }

    private static String sentenceOf(Words w) {
        int[] r = w.sentence();
        return w.text.substring(r[0], r[1]);
    }

    private static String heard(String text, int offset) {
        Words w = Words.heard(text, offset);
        return w == null ? "null" : w.word();
    }

    private static String word(String s, int at) {
        Words w = Words.at(s, at);
        return w == null ? "null" : w.word();
    }

    private static String sentence(String s, int at) {
        int[] r = Words.at(s, at).sentence();
        return s.substring(r[0], r[1]);
    }

    private static void check(String expected, String actual) {
        if (expected.equals(actual)) return;
        failures++;
        System.out.println("expected: " + expected + "\n  actual: " + actual);
    }
}
