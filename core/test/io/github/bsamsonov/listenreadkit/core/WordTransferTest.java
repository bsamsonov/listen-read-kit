package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

/** The public way from words.tsv to Anki; what is counted how is in WordActionsTest. */
final class WordTransferTest {
    public static void main(String[] args) throws IOException {
        Path file = Files.createTempFile("word-transfer-test", ".tsv");
        try {
            Files.delete(file);
            eq(new WordTransfer.Counts(0, 0, 0, false), WordTransfer.toAnki(file.toFile(), card -> AnkiResult.ADDED));
            WordsTsv words = new WordsTsv(file.toFile());
            for (String word : List.of("fox", "hare", "owl", "bee")) words.add(new Card(word, "", word.equals("hare") ? "" : "x", "", ""), LocalDate.EPOCH);
            List<String> sent = new ArrayList<>();
            eq(new WordTransfer.Counts(1, 1, 1, true), WordTransfer.toAnki(file.toFile(), card -> {
                sent.add(card.word);
                return List.of(AnkiResult.ADDED, AnkiResult.DUPLICATE, AnkiResult.NO_PERMISSION).get(sent.size() - 1);
            }));
            eq(List.of("fox", "owl", "bee"), sent);
        } finally {
            Files.deleteIfExists(file);
        }
        strip();
        tells();
        System.out.println("WordTransferTest: OK");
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
