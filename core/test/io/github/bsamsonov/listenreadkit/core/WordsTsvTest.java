package io.github.bsamsonov.listenreadkit.core;

import io.github.bsamsonov.listenreadkit.core.WordsTsv.Outcome;
import io.github.bsamsonov.listenreadkit.core.WordsTsv.Saved;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;

final class WordsTsvTest {
    private static final String HEADER = "word\tipa\ttranslation\texample\tsource\tadded\tstatus\n";
    private static final LocalDate DATE = LocalDate.of(2026, 12, 12);

    public static void main(String[] args) throws IOException {
        Path directory = Files.createTempDirectory("words-tsv-test");
        Path file = directory.resolve("words.tsv");
        try {
            WordsTsv words = new WordsTsv(file.toFile());
            check(!words.contains("Word") && Files.notExists(file), "lookup on a missing file");
            check(words.add(new Card("Fox\tTrot", "/fɒks/", "лиса\r\nтанцует", "line\nnext\rlast", "\"Book\""), DATE)
                    .equals(new Saved(Outcome.ADDED, "лиса танцует")), "first word is added");
            String first = "Fox Trot\t/fɒks/\tлиса танцует\tline next last\t\"Book\"\t2026-12-12\tnew\n";
            check(Files.readString(file, UTF_8).equals(HEADER + first), "UTF-8, header and cleaned fields");
            check(!words.contains("word"), "the header is not a word");
            words = new WordsTsv(file.toFile());
            check(words.contains("FOX TROT") && words.contains("fox\ttrot"), "case-insensitive cleaned lookup");
            check(words.add(new Card("fox trot", "", "дубль", "", ""), DATE).equals(new Saved(Outcome.OTHER, "лиса танцует")),
                    "another translation: the one in the file is told");
            check(words.add(new Card("fox trot", "", "лиса\tтанцует", "", ""), DATE).outcome() == Outcome.SAME, "the same translation");
            check(words.add(new Card("fox trot", "", "", "", ""), DATE).equals(new Saved(Outcome.SAME, "лиса танцует")),
                    "nothing to add without a translation");
            check(Files.readString(file, UTF_8).equals(HEADER + first), "duplicate leaves the file intact");

            Files.writeString(file, HEADER + first.stripTrailing(), UTF_8);
            check(words.contains("fox trot"), "complete last row without a line break is recognized");
            Card torn = new Card("Torn", "", "обрыв", "", "");
            Files.writeString(file, HEADER + first + "Torn\tpartial", UTF_8);
            check(words.add(torn, DATE).outcome() == Outcome.ADDED, "an incomplete row does not block retrying the same word");
            check(Files.readString(file, UTF_8).equals(HEADER + first
                    + "Torn\tpartial\nTorn\t\tобрыв\t\t\t2026-12-12\tnew\n"), "torn line and empty fields");
            check(words.contains("torn"), "appended row is searchable");
            fills(file);
            languages(file, first);
        } finally {
            Files.deleteIfExists(file);
            Files.delete(directory);
        }
        System.out.println("WordsTsvTest: OK");
    }

    /** A row saved without a translation gets it; every other byte of the file stays, broken UTF-8 and line ends included. */
    private static void fills(Path file) throws IOException {
        WordsTsv words = new WordsTsv(file.toFile());
        byte[] before = bytes(HEADER, "Torn\tpartial\n", "лиса\t\tfox\t\t\t2026-01-01\tnew\r\n", "\u00ff\t\u00fe\n",
                "Ель\t/x/\t"), after = bytes("\tпример\tКнига\t2026-01-02\tlearned\r\n", "last\t\t \t\t\t2026-01-03\tnew");
        before[before.length - "Ель\t/x/\t".getBytes(UTF_8).length - 2] = (byte) 0xfe;   // not UTF-8
        Files.write(file, join(before, after));
        check(words.add(new Card("ель", "/y/", "spruce, ёлка", "другой", "Other"), DATE)
                .equals(new Saved(Outcome.FILLED, "spruce, ёлка")), "an empty translation is filled in");
        byte[] filled = join(before, "spruce, ёлка".getBytes(UTF_8), after);
        check(Arrays.equals(Files.readAllBytes(file), filled), "only the translation has changed");
        check(words.add(new Card("ель", "", "ель", "", ""), DATE).outcome() == Outcome.OTHER, "a filled translation is not replaced");
        check(words.add(new Card("Last", "", "", "", ""), DATE).equals(new Saved(Outcome.SAME, " ")), "still no translation");
        check(Arrays.equals(Files.readAllBytes(file), filled), "both leave the file intact");
        check(words.add(new Card("last", "", "последний", "", ""), DATE).outcome() == Outcome.FILLED, "a row without a line break");
        check(Files.readString(file, ISO_8859_1).endsWith("last\t\t"
                + new String("последний".getBytes(UTF_8), ISO_8859_1) + "\t\t\t2026-01-03\tnew"), "still without a line break");

        String twice = HEADER + "two\t\t\t\t\t2026-01-01\tnew\ntwo\t\tдва\t\t\t2026-01-02\tnew\n";
        Files.writeString(file, twice, UTF_8);
        check(words.add(new Card("two", "", "двое", "", ""), DATE).equals(new Saved(Outcome.OTHER, "два")),
                "of two rows of a word the translated one counts");
        check(Files.readString(file, UTF_8).equals(twice), "and nothing is filled in");
        check(Files.notExists(file.resolveSibling(file.getFileName() + ".tmp")), "no temporary file is left");
    }

    private static void languages(Path file, String first) throws IOException {
        WordsTsv words = new WordsTsv(file.toFile());
        Files.writeString(file, HEADER + first, UTF_8);
        check(!words.contains("fox trot", "uk"), "lookup in another language");
        Card ukrainian = new Card("fox trot", "", "фокстрот", "", "", "uk");
        check(words.add(ukrainian, DATE).equals(new Saved(Outcome.ADDED, "фокстрот"))
                && words.add(ukrainian, DATE).outcome() == Outcome.SAME, "the same word in another language, once");
        check(words.add(new Card("fox trot", "", "інший", "", "", "uk"), DATE)
                .equals(new Saved(Outcome.OTHER, "фокстрот")), "other translation in the same language");
        check(Files.readString(file, UTF_8).equals(HEADER + first + "fox trot\t\tфокстрот\t\t\t2026-12-12\tnew\tuk\n"),
                "the language is the eighth column");
        check(words.contains("FOX TROT", "uk") && words.contains("fox\ttrot", "ru")
                && !words.contains("fox trot", "de"), "language-specific case-insensitive lookup");
        WordsTsv.Rows rows = words.read();
        check(rows.malformed() == 0 && rows.cards().size() == 2
                && rows.cards().get(0).lang.equals("ru") && rows.cards().get(1).lang.equals("uk"), "languages are read back");

        String old = HEADER + "dog\t\t\t\t\t2026-01-01\tnew\r\n";
        String empty = "Dog\t/x/\t\tSample\tBook\t2026-01-02\tlearned\tde";
        Files.writeString(file, old + empty, UTF_8);
        check(words.add(new Card("Dog", "", "Hund", "", "", "de"), DATE)
                .equals(new Saved(Outcome.FILLED, "Hund")), "fill only the German row");
        String filled = empty.replace("\t/x/\t\t", "\t/x/\tHund\t");
        check(Files.readString(file, UTF_8).equals(old + filled), "only the German translation has changed");
        check(words.add(new Card("dog", "", "собака", "", ""), DATE)
                .equals(new Saved(Outcome.FILLED, "собака")), "fill only the Russian row");
        String both = old.replace("dog\t\t\t", "dog\t\tсобака\t") + filled;
        check(Files.readString(file, UTF_8).equals(both), "the German row and the Russian row format stay intact");
        check(words.add(new Card("dog", "", "chien", "", "", "fr"), DATE).outcome() == Outcome.ADDED,
                "a new language is added");
        check(Files.readString(file, UTF_8).equals(both + "\ndog\t\tchien\t\t\t2026-12-12\tnew\tfr\n"),
                "other rows stay intact");

        Files.writeString(file, HEADER + "dog\t\tbad\t\t\t2026-12-12\tnew\t\n", UTF_8);
        check(words.read().malformed() == 1 && !words.contains("dog", "ru") && !words.contains("dog", "de"),
                "an invalid eighth column is malformed");
        check(words.add(new Card("dog", "", "Hund", "", "", "de"), DATE).outcome() == Outcome.ADDED,
                "a malformed row does not block a valid row");
        check(!words.contains("dog"), "the old lookup means Russian");
    }

    private static byte[] bytes(String... parts) { return String.join("", parts).getBytes(UTF_8); }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.writeBytes(part);
        return out.toByteArray();
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
