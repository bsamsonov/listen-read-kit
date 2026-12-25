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
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(folder);
            Files.delete(dir);
        }
        System.out.println("UnsavedTranslationsTest: OK");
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
