package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;
import static java.nio.charset.StandardCharsets.UTF_8;

final class OwnTranslationsTest {
    private static final String HEADER = "own-translations\t1\nword\tlang\tpos\ttranslations\tchanged\n";
    private static final LocalDate DATE = LocalDate.of(2026, 12, 23);

    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory("own-translations-test");
        Path file = dir.resolve("own_translations.tsv");
        try {
            roundTrip(file);
            senses(file);
            malformed(file);
            invalid(file, "word\ttranslation\nfox\tлиса\n");
            invalid(file, HEADER.replace("\t1\n", "\t2\n"));
            empty(file);
        } finally {
            Files.deleteIfExists(file);
            Files.delete(dir);
        }
        System.out.println("OwnTranslationsTest: OK");
    }

    private static void roundTrip(Path file) throws IOException {
        OwnTranslations own = new OwnTranslations(file.toFile());
        eq(null, own.find("fox", "ru"));
        own.remove("fox", "ru");
        eq(false, own.put("fox", "ru", "", DATE));
        eq(false, own.put(" \n", "ru", "лиса", DATE));
        eq(false, Files.exists(file));
        eq(false, own.put(" Don't\nknow ", "ru", " не\tзнаю ", DATE));
        eq(HEADER + "Don't know\tru\t\tне знаю\t2026-12-23\n", Files.readString(file, UTF_8));
        own = new OwnTranslations(file.toFile());
        entry(own.find("DON’T\nKNOW", "ru"), "Don't know", List.of(""), List.of("не знаю"));
        eq(null, own.find("don't know", "RU"));
        eq(false, own.put("don't know", "de", "weiß nicht", DATE));
        eq(true, own.put("Don’t know", "ru", "не ведаю", DATE));
        eq(HEADER + "Don’t know\tru\t\tне ведаю\t2026-12-23\n"
                + "don't know\tde\t\tweiß nicht\t2026-12-23\n", Files.readString(file, UTF_8));
        own.remove("DON'T KNOW", "ru");
        eq(null, own.find("don't know", "ru"));
        entry(own.find("don't know", "de"), "don't know", List.of(""), List.of("weiß nicht"));
        own.remove("don't know", "de");
        eq(HEADER, Files.readString(file, UTF_8));
    }

    private static void senses(Path file) throws IOException {
        String first = "Bear\tru\tnoun\tмедведь\t2026-01-01\r\n";
        String other = "wolf\tru\tnoun\tволк\t2026-01-02\n";
        String last = "bear\tru\tverb\tнести\t2026-01-03";
        String before = HEADER + first + other + last;
        Files.writeString(file, before, UTF_8);
        OwnTranslations own = new OwnTranslations(file.toFile());
        entry(own.find("BEAR", "ru"), "Bear", List.of("noun", "verb"), List.of("медведь", "нести"));
        eq(false, own.put("bear", "ru", "медведь; нести", DATE));
        eq(false, own.put("bear", "ru", " \n\t\u00a0", DATE));
        eq(before, Files.readString(file, UTF_8));
        eq(true, own.put("bear", "ru", "терпеть", DATE));
        eq(HEADER + "bear\tru\t\tтерпеть\t2026-12-23\r\n" + other, Files.readString(file, UTF_8));
        Files.writeString(file, HEADER + last, UTF_8);
        eq(false, own.put("fox", "ru", "лиса", DATE));
        eq(HEADER + last + "\nfox\tru\t\tлиса\t2026-12-23\n", Files.readString(file, UTF_8));
        Files.writeString(file, HEADER + last, UTF_8);
        eq(true, own.put("bear", "ru", "терпеть", DATE));
        eq(HEADER + "bear\tru\t\tтерпеть\t2026-12-23", Files.readString(file, UTF_8));
        own.remove("bear", "ru");
        eq(HEADER, Files.readString(file, UTF_8));
        String spaced = HEADER + "bear\tru\tnoun\tбелый\u00a0медведь\t2026-01-01\n";
        Files.writeString(file, spaced, UTF_8);
        eq(false, own.put("bear", "ru", "белый\u00a0медведь", DATE));
        eq(spaced, Files.readString(file, UTF_8));
    }

    private static void malformed(Path file) throws IOException {
        String bad = "fox\tru\tpartial\r\nfox\tru\t\tbad date\tyesterday\nfox\tru\t\tbad?\t2026-01-01\n";
        byte[] bytes = (HEADER + bad).getBytes(UTF_8);
        bytes[HEADER.length() + bad.indexOf('?')] = (byte) 0xff;
        Files.write(file, bytes);
        OwnTranslations own = new OwnTranslations(file.toFile());
        eq(null, own.find("fox", "ru"));
        eq(false, own.put("fox", "ru", "лиса", DATE));
        eq(true, own.put("fox", "ru", "лис", DATE));
        entry(own.find("fox", "ru"), "fox", List.of(""), List.of("лис"));
        own.remove("fox", "ru");
        eq(true, Arrays.equals(bytes, Files.readAllBytes(file)));
    }

    private static void invalid(Path file, String content) throws IOException {
        Files.writeString(file, content, UTF_8);
        OwnTranslations own = new OwnTranslations(file.toFile());
        fails(() -> own.find("fox", "ru"));
        eq(content, Files.readString(file, UTF_8));
        fails(() -> own.put("fox", "ru", "лиса", DATE));
        eq(content, Files.readString(file, UTF_8));
        fails(() -> own.put("fox", "ru", "", DATE));
        eq(content, Files.readString(file, UTF_8));
        fails(() -> own.remove("fox", "ru"));
        eq(content, Files.readString(file, UTF_8));
    }

    private static void empty(Path file) throws IOException {
        Files.write(file, new byte[0]);
        OwnTranslations own = new OwnTranslations(file.toFile());
        eq(null, own.find("fox", "ru"));
        own.remove("fox", "ru");
        eq(false, own.put("fox", "ru", "", DATE));
        eq(0L, Files.size(file));
        eq(false, own.put("fox", "ru", "лиса", DATE));
        eq(HEADER + "fox\tru\t\tлиса\t2026-12-23\n", Files.readString(file, UTF_8));
        Files.writeString(file, "own-translations\t1", UTF_8);
        Path cutOff = file.resolveSibling(file.getFileName() + ".tmp");   // of a write that was cut off
        Files.writeString(cutOff, "own-tr", UTF_8);
        eq(false, own.put("fox", "ru", "лиса", DATE));
        eq(HEADER + "fox\tru\t\tлиса\t2026-12-23\n", Files.readString(file, UTF_8));
        eq(false, Files.exists(cutOff));
    }

    private static void entry(WordDict.Entry entry, String word, List<String> pos, List<String> translations) {
        eq(word, entry.headword);
        eq(pos, entry.senses.stream().map(s -> s.pos).toList());
        eq(translations, entry.senses.stream().map(s -> s.translations).toList());
        for (WordDict.Sense s : entry.senses) eq("", s.gloss);
    }

    private interface Operation { void run() throws IOException; }

    private static void fails(Operation operation) throws IOException {
        try {
            operation.run();
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("accepted an unknown file format");
    }
}
