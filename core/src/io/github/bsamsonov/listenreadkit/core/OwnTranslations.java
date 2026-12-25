package io.github.bsamsonov.listenreadkit.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static java.nio.charset.StandardCharsets.UTF_8;

/** The reader's own dictionary, shared by cards and independent of saved words. */
public final class OwnTranslations {
    private static final String VERSION = "own-translations\t1";
    private static final String COLUMNS = "word\tlang\tpos\ttranslations\tchanged\n";
    private static final String HEADER = VERSION + "\n" + COLUMNS;
    private final File file;

    public OwnTranslations(File file) { this.file = file; }

    public WordDict.Entry find(String word, String lang) throws IOException {
        synchronized (OwnTranslations.class) {
            return entry(matching(bytes(), word, lang));
        }
    }

    private static WordDict.Entry entry(List<Row> rows) {
        if (rows.isEmpty()) return null;
        List<WordDict.Sense> senses = new ArrayList<>();
        for (Row row : rows) senses.add(new WordDict.Sense(row.fields[2], "", row.fields[3]));
        return new WordDict.Entry(rows.get(0).fields[0], senses);
    }

    /** Returns true only when an earlier translation was replaced. */
    public boolean put(String word, String lang, String translation, LocalDate changed) throws IOException {
        synchronized (OwnTranslations.class) {
            byte[] bytes = bytes();
            String text = WordActions.ownTranslation(translation);
            if (text.isEmpty() || WordActions.key(word).isEmpty()) return false;
            List<Row> rows = matching(bytes, word, lang);
            List<String> previous = new ArrayList<>();
            for (Row row : rows) previous.add(row.fields[3]);
            if (text.equals(WordActions.ownTranslation(String.join("; ", previous)))) return false;
            String line = String.join("\t", WordActions.line(word), lang, "", text, changed.toString());
            rewrite(bytes, rows, line);
            return !rows.isEmpty();
        }
    }

    /** The rows of a word as they are in the file, for {@link #restore}; null if there are none. */
    String record(String word, String lang) throws IOException {
        synchronized (OwnTranslations.class) {
            return record(bytes(), word, lang);
        }
    }

    private static String record(byte[] bytes, String word, String lang) {
        List<Row> rows = matching(bytes, word, lang);
        if (rows.isEmpty()) return null;
        ByteArrayOutputStream record = new ByteArrayOutputStream();
        for (Row row : rows) {
            int end = row == rows.get(rows.size() - 1) ? row.textEnd : row.end;
            record.write(bytes, row.start, end - row.start);
        }
        return new String(record.toByteArray(), UTF_8);
    }

    /** What {@link #find} would give for a {@link #record}. */
    static WordDict.Entry entry(String record, String word, String lang) {
        return record == null ? null : entry(matching((HEADER + record).getBytes(UTF_8), word, lang));
    }

    /** Puts back the rows {@link #record} gave, null for none. Returns whether the file has changed. */
    boolean restore(String word, String lang, String record) throws IOException {
        synchronized (OwnTranslations.class) {
            byte[] bytes = bytes();
            if (Objects.equals(record, record(bytes, word, lang))) return false;
            rewrite(bytes, matching(bytes, word, lang), record);
            return true;
        }
    }

    public void remove(String word, String lang) throws IOException {
        synchronized (OwnTranslations.class) {
            byte[] bytes = bytes();
            List<Row> rows = matching(bytes, word, lang);
            if (!rows.isEmpty()) rewrite(bytes, rows, null);
        }
    }

    private byte[] bytes() throws IOException {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file.toPath());
        } catch (NoSuchFileException e) {
            return new byte[0];
        }
        if (bytes.length != 0 && !VERSION.equals(new String(bytes, 0, lineEnd(bytes, 0), UTF_8))) {
            throw new IOException("Unknown own translations format");
        }
        return bytes;
    }

    /** The whole row including its line ending, with the end of the text before that ending. */
    private record Row(int start, int textEnd, int end, String[] fields) {}

    private static int lineEnd(byte[] bytes, int start) {
        int end = start;
        while (end < bytes.length && bytes[end] != '\n' && bytes[end] != '\r') end++;
        return end;
    }

    private static int nextLine(byte[] bytes, int end) {
        if (end < bytes.length && bytes[end] == '\r') end++;
        if (end < bytes.length && bytes[end] == '\n') end++;
        return end;
    }

    private static List<Row> matching(byte[] bytes, String word, String lang) {
        String key = WordActions.key(word);
        List<Row> rows = new ArrayList<>();
        for (int start = nextLine(bytes, lineEnd(bytes, 0)), end; start < bytes.length; start = end) {
            int textEnd = lineEnd(bytes, start);
            end = nextLine(bytes, textEnd);
            String[] fields;
            try {
                fields = UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, start, textEnd - start)).toString().split("\t", -1);
                if (fields.length != 5 || fields[1].isEmpty() || !lang.equals(fields[1]) || !key.equalsIgnoreCase(WordActions.key(fields[0]))
                        || key.isEmpty() || WordActions.ownTranslation(fields[3]).isEmpty()) continue;
                LocalDate.parse(fields[4]);
            } catch (CharacterCodingException | DateTimeParseException e) {
                continue;
            }
            rows.add(new Row(start, textEnd, end, fields));
        }
        return rows;
    }

    private void rewrite(byte[] bytes, List<Row> rows, String line) throws IOException {
        ByteArrayOutputStream contents = new ByteArrayOutputStream();
        int from = 0;
        for (Row row : rows) {
            contents.write(bytes, from, row.start - from);
            if (from == 0 && line != null) {
                contents.write(line.getBytes(UTF_8));
                contents.write(bytes, row.textEnd, row.end - row.textEnd);
            }
            from = row.end;
        }
        contents.write(bytes, from, bytes.length - from);
        if (rows.isEmpty()) {
            if (bytes.length == 0) contents.write(HEADER.getBytes(UTF_8));
            else {
                if (bytes[bytes.length - 1] != '\n' && bytes[bytes.length - 1] != '\r') contents.write('\n');
                if (nextLine(bytes, lineEnd(bytes, 0)) == bytes.length) contents.write(COLUMNS.getBytes(UTF_8));
            }
            contents.write((line + "\n").getBytes(UTF_8));
        }
        File next = new File(file.getAbsoluteFile().getParentFile(), file.getName() + ".tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(next)) {
                contents.writeTo(out);
                out.getFD().sync();
            }
            Files.move(next.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            next.delete();
        }
    }
}
