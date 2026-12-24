package io.github.bsamsonov.listenreadkit.core;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Saved words, one line per word and language. Russian rows have seven columns; other languages have an eighth. */
@Internal
public final class WordsTsv {
    private static final String HEADER = "word\tipa\ttranslation\texample\tsource\tadded\tstatus";
    private final File file;

    public enum Outcome { ADDED, FILLED, SAME, OTHER }

    /** What has become of a word; the translation is the one in the file now. */
    public record Saved(Outcome outcome, String translation) {}

    public record Rows(List<Card> cards, int malformed) {}

    public WordsTsv(File file) {
        this.file = file;
    }

    /**
     * Appends a line with status new and adds the header to an empty file. A word that is there in the same language
     * without a translation gets this one and keeps its other columns; a word with another translation is left as it is.
     */
    public Saved add(Card card, LocalDate added) throws IOException {
        synchronized (WordsTsv.class) {
            String translation = clean(card.translation);
            byte[] bytes = bytes();
            Row row = find(bytes, card.word, card.lang);
            if (row != null) {
                if (Whitespace.isBlank(translation) || translation.equals(row.translation)) return new Saved(Outcome.SAME, row.translation);
                if (!Whitespace.isBlank(row.translation)) return new Saved(Outcome.OTHER, row.translation);
                replace(bytes, row.start, row.end, translation);
                return new Saved(Outcome.FILLED, translation);
            }
            String line = String.join("\t", clean(card.word), clean(card.ipa), translation,
                    clean(card.example), clean(card.source), added.toString(), "new")
                    + (TargetLang.isBuiltIn(card.lang) ? "" : "\t" + card.lang) + "\n";
            String prefix = bytes.length == 0 ? HEADER + "\n" : bytes[bytes.length - 1] == '\n' ? "" : "\n";
            try (RandomAccessFile out = new RandomAccessFile(file, "rw")) {
                long length = out.length();
                out.seek(length);
                try {
                    out.write((prefix + line).getBytes(UTF_8));
                } catch (IOException e) {   // half a line could pass for a row in another language
                    try {
                        out.setLength(length);
                    } catch (IOException rollback) {
                        e.addSuppressed(rollback);
                    }
                    throw e;
                }
            }
            return new Saved(Outcome.ADDED, translation);
        }
    }

    boolean contains(String word) throws IOException {
        return contains(word, TargetLang.BUILT_IN);
    }

    public boolean contains(String word, String lang) throws IOException {
        synchronized (WordsTsv.class) {
            return find(bytes(), word, lang) != null;
        }
    }

    private byte[] bytes() throws IOException {
        try {
            return Files.readAllBytes(file.toPath());
        } catch (NoSuchFileException e) {
            return new byte[0];
        }
    }

    /** The translation column of a saved word and its place in the file: [start, end) in bytes. */
    private record Row(String translation, int start, int end) {}

    /** The line of the word, one with a translation before one without; null if there is none. */
    private static Row find(byte[] bytes, String word, String lang) {
        String key = WordActions.key(clean(word));
        Row empty = null;
        for (int start = 0, end; start < bytes.length; start = end + 1) {
            end = start;
            while (end < bytes.length && bytes[end] != '\n' && bytes[end] != '\r') end++;
            String line = new String(bytes, start, end - start, UTF_8);
            if (HEADER.equals(line)) continue;
            String[] columns = line.split("\t", -1);
            if (!complete(columns) || !key.equalsIgnoreCase(WordActions.key(columns[0])) || !lang.equals(lang(columns))) continue;
            // Counted in bytes: the line may hold broken UTF-8, which does not survive decoding
            int from = start;
            for (int tabs = 0; tabs < 2; from++) if (bytes[from] == '\t') tabs++;
            int to = from;
            while (bytes[to] != '\t') to++;
            Row row = new Row(columns[2], from, to);
            if (!Whitespace.isBlank(columns[2])) return row;
            if (empty == null) empty = row;
        }
        return empty;
    }

    /** Puts the text in place of [start, end); the file is replaced as a whole, so a failure leaves the old one. */
    private void replace(byte[] bytes, int start, int end, String text) throws IOException {
        File next = new File(file.getAbsoluteFile().getParentFile(), file.getName() + ".tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(next)) {
                out.write(bytes, 0, start);
                out.write(text.getBytes(UTF_8));
                out.write(bytes, end, bytes.length - end);
                out.getFD().sync();
            }
            Files.move(next.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            next.delete();   // still there only after a failure, which must not be hidden by one more
        }
    }

    public Rows read() throws IOException {
        List<Card> cards = new ArrayList<>();
        int malformed = 0;
        // Read a complete snapshot while a word card may be appending to the same file.
        synchronized (WordsTsv.class) {
            try (BufferedReader in = open()) {
                String line;
                while ((line = in.readLine()) != null) {
                    if (HEADER.equals(line)) continue;
                    String[] columns = line.split("\t", -1);
                    if (complete(columns)) {
                        cards.add(new Card(columns[0], columns[1], columns[2], columns[3], columns[4], lang(columns)));
                    } else malformed++;
                }
            } catch (NoSuchFileException ignored) {
                // No words have been saved yet.
            }
        }
        return new Rows(cards, malformed);
    }

    private static boolean complete(String[] columns) {
        return columns.length == 7 || columns.length == 8 && columns[7].matches("[a-z]{2,3}");
    }

    private static String lang(String[] columns) { return columns.length == 7 ? TargetLang.BUILT_IN : columns[7]; }

    private BufferedReader open() throws IOException {
        return new BufferedReader(new InputStreamReader(Files.newInputStream(file.toPath()), UTF_8));
    }

    private static String clean(String value) {
        return value == null ? "" : value.replaceAll("\\t|\\R", " ");
    }
}
