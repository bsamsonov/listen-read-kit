package docs.core;

import io.github.bsamsonov.listenreadkit.core.Words;

import java.util.List;

public final class TapAWord {
    public static void main(String[] args) {
        String text = "Mr. Lee gave up. He didn’t look well-fed.";

        int offset = text.indexOf("ave up");                    // where the tap or the highlight is
        Words word = Words.next(text, Math.max(0, offset - 1));
        if (word == null) throw new AssertionError("no word");
        int[] s = word.sentence();                              // {start, end}, end exclusive
        String sentence = text.substring(s[0], s[1]);
        List<String> expressions = word.expressions();          // "give up" is among them

        check(word.word().equals("gave") && !word.isPhrase());
        check(sentence.equals("Mr. Lee gave up."));
        check(expressions.contains("give up") && expressions.contains("lee gave up"));
        check(!expressions.contains("gave"));

        int from = text.indexOf("gave");
        Words selection = Words.range(text, from, from + "gave up".length());
        check(selection.isPhrase());
        check(selection.expressions().equals(List.of("gave up", "give up")));

        int fed = text.indexOf("fed");
        check(Words.next(text, fed).word().equals("well-fed"));
        check(Words.heard(text, fed).word().equals("fed"));
        check(Words.heard(text, text.length()) == null);
        check(Words.next(text, text.length()) == null);

        String newer = "Then Mr. Lee gave up. He didn’t look well-fed.";
        Words moved = word.in(newer);                           // null if the word is gone
        check(moved != null && moved.start == newer.indexOf("gave"));
        check(word.in("He left.") == null);
        check(Words.heard(text, fed).in(newer) == null);        // a part of a hyphenated word is not found again
        check(selection.in(newer) == null);                     // nor is a selection

        check(Words.next("didn＇t", 0).word().equals("didn"));
        check(Words.next("cafe\u0301", 0).word().equals("cafe\u0301"));
        check(Words.next("the dogs' bones", 4).word().equals("dogs"));
        check(Words.next("gave\nup", 0).expressions().isEmpty());

        check(Words.isEnglish("en-GB") && !Words.isEnglish("de"));
        check(Words.canTranslate("", "word") && !Words.canTranslate("", "42") && !Words.canTranslate("de", "word"));
        check(Words.ABBREVIATION.matcher("Ask Dr. ").matches());
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
