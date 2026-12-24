package io.github.bsamsonov.listenreadkit.text;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

/** Texts in one-byte encodings that name none: Western ones and Russian ones are told apart by their words. */
final class WesternTextTest {
    private static void keeps(String charset, String... lines) throws IOException {
        byte[] bytes = String.join("\n\n", lines).getBytes(Charset.forName(charset));
        eq(List.of(lines), Books.open(new ByteArrayInputStream(bytes), "book.txt").blocks.stream().map(b -> b.text).toList());
    }

    public static void main(String[] args) throws IOException {
        keeps("windows-1252", "They met in a caf\u00e9.");
        keeps("windows-1252", "It cost \u00a35, or \u00bd of a crown.", "Plain words.");
        keeps("windows-1252", "\u201cM\u00fcller\u201d \u2014 na\u00efve, he said\u2026", "The Bront\u00ebs");
        // French has words of one accented letter, and \u00e9t\u00e9 begins and ends with one
        keeps("windows-1252", "Il va \u00e0 Paris cet \u00e9t\u00e9. \u00c0 bient\u00f4t !");
        keeps("windows-1251", "\u041e\u043d \u0436\u0438\u043b \u0432 \u041c\u043e\u0441\u043a\u0432\u0435.");
        keeps("windows-1251", "A short English preface of many words.", "\u0414\u0430.");
        // Letters typed in the wrong layout and Russian endings of Latin names do not make a Russian book a Western one
        keeps("windows-1251", "\u0423 PC-\u0448\u043d\u0438\u043a\u043e\u0432 \u0438 IBM\u043e\u0432\u0446\u0435\u0432 \u0441\u0432\u043e\u0438 \u043f\u0440\u0438\u0432\u044b\u0447\u043a\u0438.");
        keeps("windows-1251", "\u0406\u0432\u0430\u043d \u0457\u0432 \u0431\u043e\u0440\u0449 \u0456 \u0454 \u0449\u0430\u0441\u043b\u0438\u0432\u0438\u0439.");

        byte[] html = "<html><head><title>Caf\u00e9</title></head><body><p>Na\u00efve</p></body></html>".getBytes(Charset.forName("windows-1252"));
        eq("Caf\u00e9", Books.metadata(new ByteArrayInputStream(html), "book.html").title());
        eq("Na\u00efve", Books.open(new ByteArrayInputStream(html), "book.html").blocks.get(0).text);
        System.out.println("WesternTextTest: OK");
    }
}
