package io.github.bsamsonov.listenreadkit.core;

import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class StripAndTellsTest {
    public static void main(String[] args) {
        strip();
        tells();
        System.out.println("StripAndTellsTest: OK");
    }

    private static void strip() {
        eq("a b", Words.strip(" \t\u2003a b\n"));
        eq("", Words.strip(" "));
        eq("\u00a0a", Words.strip("\u00a0a "));   // as String.strip: a no-break space stays
        for (String s : List.of("", "a", "\u3000a\u2028", "\u0085a", " \ud83d\ude00 ")) eq(s.strip(), Words.strip(s));
    }

    private static void tells() {
        for (AnkiResult result : AnkiResult.values()) {
            eq(true, WordActions.tells(result, false));
            eq(result != AnkiResult.ADDED && result != AnkiResult.DUPLICATE, WordActions.tells(result, true));
        }
    }
}
