package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

/** A file in a folder that is not there cannot be written: as on a full phone, and creating the folder is making room. */
final class UnsavedTranslationsTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 25);

    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory("unsaved-translations-test");
        Path folder = dir.resolve("files"), file = folder.resolve("own_translations.tsv");
        try {
            OwnTranslations own = new OwnTranslations(file.toFile());
            UnsavedTranslations unsaved = new UnsavedTranslations();
            eq(false, unsaved.retry(own, DATE));
            fails(() -> unsaved.put(own, "Don\u2019t  know", "ru", " не\nзнаю ", DATE));
            fails(() -> unsaved.put(own, "fox", "ru", "лиса", DATE));
            fails(() -> unsaved.put(own, "fox", "ru", "лис", DATE));
            eq("не знаю", text(unsaved.find(own, "don't know", "ru")));
            eq("лис", text(unsaved.find(own, "FOX", "ru")));
            eq(null, unsaved.find(own, "fox", "de"));
            eq(false, unsaved.retry(own, DATE));
            eq("лис", text(unsaved.find(own, "fox", "ru")));

            Files.createDirectory(folder);
            eq(true, unsaved.retry(own, DATE));
            eq("лис", text(own.find("fox", "ru")));
            eq("не знаю", text(own.find("don't know", "ru")));
            eq(false, unsaved.retry(own, DATE));

            eq(new UnsavedTranslations.Stored(false, false), unsaved.put(own, "fox", "ru", "лис", DATE));
            eq(new UnsavedTranslations.Stored(true, true), unsaved.put(own, "fox", "ru", "лиса", DATE));
            eq(new UnsavedTranslations.Stored(true, false), unsaved.put(own, "wolf", "ru", "волк", DATE));

            // Typed over the one in the file, then the old one again: nothing newer may come back later
            String saved = Files.readString(file);
            Files.writeString(file, "another format");
            fails(() -> unsaved.put(own, "fox", "ru", "лисица", DATE));
            eq("лисица", text(unsaved.find(own, "fox", "ru")));
            fails(() -> unsaved.find(own, "wolf", "ru"));
            fails(() -> unsaved.remove(own, "fox", "ru"));
            eq("лисица", text(unsaved.find(own, "fox", "ru")));
            Files.writeString(file, saved);
            eq(false, unsaved.put(own, "fox", "ru", "лиса", DATE).changed());
            eq(false, unsaved.retry(own, DATE));
            eq("лиса", text(unsaved.find(own, "fox", "ru")));

            Files.writeString(file, "another format");
            fails(() -> unsaved.put(own, "fox", "ru", "лисица", DATE));
            Files.writeString(file, saved);
            unsaved.remove(own, "fox", "ru");
            eq(null, unsaved.find(own, "fox", "ru"));
            eq(false, unsaved.retry(own, DATE));

            // One word for the file, whatever its letters become in lower case: the older text must not come back
            Files.writeString(file, "another format");
            fails(() -> unsaved.put(own, "D\u0130Y", "ru", "старое", DATE));
            Files.writeString(file, saved);
            unsaved.put(own, "DIY", "ru", "новое", DATE);
            eq(false, unsaved.retry(own, DATE));
            eq("новое", text(unsaved.find(own, "DIY", "ru")));

            // One that cannot be written does not hold up the others
            Files.writeString(file, "another format");
            fails(() -> unsaved.put(own, "fox", null, "x", DATE));
            fails(() -> unsaved.put(own, "bear", "ru", "медведь", DATE));
            Files.writeString(file, saved);
            eq(true, unsaved.retry(own, DATE));
            eq("медведь", text(own.find("bear", "ru")));

            cancelledEdit(own, unsaved, file);
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(folder);
            Files.delete(dir);
        }
        System.out.println("UnsavedTranslationsTest: OK");
    }

    /** The edit is written when the app is left; back in it, the reader cancels. */
    private static void cancelledEdit(OwnTranslations own, UnsavedTranslations unsaved, Path file) throws IOException {
        // There was no own translation
        unsaved.put(own, "owl", "ru", "опечатка", DATE);
        eq(true, unsaved.restore(own, "owl", "ru", null, DATE));
        eq(null, unsaved.find(own, "owl", "ru"));
        eq(false, unsaved.restore(own, "owl", "ru", null, DATE));

        // Neither the edit nor the cancelling reaches the file: the edit must not come back when the file is well again
        String without = Files.readString(file);
        Files.writeString(file, "another format");
        fails(() -> unsaved.put(own, "owl", "ru", "опечатка", DATE));
        fails(() -> unsaved.restore(own, "owl", "ru", null, DATE));
        Files.writeString(file, without);
        eq(false, unsaved.retry(own, DATE));
        eq(null, unsaved.find(own, "owl", "ru"));

        // There was one, and it comes back in its place, in its language only
        unsaved.put(own, "owl", "ru", "сова", DATE);
        unsaved.put(own, "owl", "de", "Eule", DATE);
        String before = Files.readString(file);
        WordDict.Entry old = unsaved.find(own, "owl", "ru");
        unsaved.put(own, "owl", "ru", "опечатка", DATE);
        eq(true, unsaved.restore(own, "owl", "ru", old, DATE));
        eq(before, Files.readString(file));

        // The edit has not reached the file: it must not get there later either
        Files.writeString(file, "another format");
        fails(() -> unsaved.put(own, "owl", "ru", "опечатка", DATE));
        Files.writeString(file, before);
        eq(false, unsaved.restore(own, "owl", "ru", old, DATE));
        eq(false, unsaved.retry(own, DATE));
        eq(before, Files.readString(file));

        // The old one cannot be written now: it is kept as what the reader typed last
        unsaved.put(own, "owl", "ru", "опечатка", DATE);
        String edited = Files.readString(file);
        Files.writeString(file, "another format");
        fails(() -> unsaved.restore(own, "owl", "ru", old, DATE));
        Files.writeString(file, edited);
        eq("сова", text(unsaved.find(own, "owl", "ru")));
        eq(true, unsaved.retry(own, DATE));
        eq(before, Files.readString(file));
    }

    private static String text(WordDict.Entry entry) { return entry.senses.get(0).translations; }

    private interface Operation { void run() throws IOException; }

    private static void fails(Operation operation) {
        try {
            operation.run();
        } catch (IOException | NullPointerException expected) {
            return;
        }
        throw new AssertionError("written");
    }
}
