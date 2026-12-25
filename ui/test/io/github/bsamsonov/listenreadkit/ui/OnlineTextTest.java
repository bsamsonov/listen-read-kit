package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.ui.TranslationSource.Kind;
import io.github.bsamsonov.listenreadkit.ui.TranslationSource.Request;

/** What of a request may leave the device: never the sentence, never a single name. */
final class OnlineTextTest {
    public static void main(String[] args) {
        eq("don't", new Request("Don\u2019t", "Don\u2019t go.", "ru", Kind.WORD));
        eq(null, new Request("Unwin", "We met Unwin.", "ru", Kind.WORD));
        eq(null, new Request("1984", "It was 1984.", "ru", Kind.WORD));
        eq("met Unwin", new Request("met\nUnwin,", "We met\nUnwin, then.", "ru", Kind.PHRASE));
        eq(null, new Request("a".repeat(401), "", "ru", Kind.PHRASE));
        eq(null, new Request("We met Unwin.", "We met Unwin.", "ru", Kind.SENTENCE));
        System.out.println("OnlineTextTest: OK");
    }

    private static void eq(String expected, Request request) {
        String text = request.onlineText();
        if (expected == null ? text != null : !expected.equals(text)) throw new AssertionError(request + ": " + text);
    }
}
