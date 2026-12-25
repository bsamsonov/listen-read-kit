package io.github.bsamsonov.listenreadkit.core;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

/** The field Word of a note which was changed in the editor of Anki. */
final class AnkiEditedWordTest {
    public static void main(String[] args) {
        same(true, "give&nbsp;up", "give up");
        same(true, "give&#160;up", "give up");
        same(true, "give&#xA0;up", "give up");
        same(true, "don&#8217;t", "don't");
        same(true, "don&rsquo;t", "don\u2019t");
        same(true, "caf&#233;", "caf\u00e9");
        same(true, "well&mdash;known", "well\u2014known");
        same(true, "&#x1F98A;", "\ud83e\udd8a");
        same(false, "&amp;nbsp;", " ");
        same(true, "&amp;#8217;", "&#8217;");
        same(true, "&unknown;", "&unknown;");
        same(true, "&#9999999;", "&#9999999;");
        same(true, "AT&T; R&D", "at&t; r&d");
        System.out.println("AnkiEditedWordTest: OK");
    }

    private static void same(boolean expected, String field, String word) {
        eq(expected, AnkiFormat.sameWord(field + AnkiFormat.SEPARATOR, word));
    }
}
