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
        String typed = "опечатка";
        UnsavedTranslations.Edit edit = new UnsavedTranslations.Edit();
        eq(false, unsaved.cancel(own, edit));
        unsaved.put(own, "owl", "ru", typed, DATE, edit);
        eq(true, unsaved.cancel(own, edit));
        eq(null, unsaved.find(own, "owl", "ru"));
        eq(false, unsaved.cancel(own, edit));

        // Neither the edit nor the cancelling reaches the file: the edit must not come back when the file is well again
        String without = Files.readString(file);
        Files.writeString(file, "another format");
        UnsavedTranslations.Edit unwritten = new UnsavedTranslations.Edit();
        fails(() -> unsaved.put(own, "owl", "ru", typed, DATE, unwritten));
        eq(false, unsaved.cancel(own, unwritten));
        Files.writeString(file, without);
        eq(null, unsaved.find(own, "owl", "ru"));
        eq(false, unsaved.retry(own, DATE));

        // The edit is in the file and cannot be removed now: it is not shown, and it is removed later
        UnsavedTranslations.Edit stuck = new UnsavedTranslations.Edit();
        unsaved.put(own, "owl", "ru", typed, DATE, stuck);
        String edited = Files.readString(file);
        Files.writeString(file, "another format");
        fails(() -> unsaved.cancel(own, stuck));
        Files.writeString(file, edited);
        eq(null, unsaved.find(own, "owl", "ru"));
        eq(true, unsaved.retry(own, DATE));
        eq(null, own.find("owl", "ru"));

        // There were two rows, with their spelling and dates: they come back as they were, in their language only
        Files.writeString(file, without + "Owl\tru\tnoun\tсова\t2026-12-01\nowl\tru\tverb\tухать\t2026-12-02\n");
        unsaved.put(own, "owl", "de", "Eule", DATE);
        String before = Files.readString(file);
        edit = new UnsavedTranslations.Edit();
        unsaved.put(own, "owl", "ru", "черновик", DATE, edit);
        unsaved.put(own, "owl", "ru", typed, DATE, edit);
        eq(true, unsaved.cancel(own, edit));
        eq(before, Files.readString(file));

        // The edit has not reached the file: it must not get there later either
        UnsavedTranslations.Edit late = new UnsavedTranslations.Edit();
        Files.writeString(file, "another format");
        fails(() -> unsaved.put(own, "owl", "ru", typed, DATE, late));
        Files.writeString(file, before);
        eq(false, unsaved.cancel(own, late));
        eq(false, unsaved.retry(own, DATE));
        eq(before, Files.readString(file));

        // It has got there with a later tap on a word
        UnsavedTranslations.Edit retried = new UnsavedTranslations.Edit();
        Files.writeString(file, "another format");
        fails(() -> unsaved.put(own, "owl", "ru", typed, DATE, retried));
        Files.writeString(file, before);
        eq(true, unsaved.retry(own, DATE));
        eq(true, unsaved.cancel(own, retried));
        eq(before, Files.readString(file));

        // The app is left twice, and only the first text reaches the file: nothing of the edit stays
        UnsavedTranslations.Edit twice = new UnsavedTranslations.Edit();
        unsaved.put(own, "owl", "ru", "черновик", DATE, twice);
        edited = Files.readString(file);
        Files.writeString(file, "another format");
        fails(() -> unsaved.put(own, "owl", "ru", typed, DATE, twice));
        Files.writeString(file, edited);
        eq(true, unsaved.cancel(own, twice));
        eq(before, Files.readString(file));
        eq(false, unsaved.retry(own, DATE));

        // The old rows cannot be written now: they are shown, and they come back later as they were
        UnsavedTranslations.Edit full = new UnsavedTranslations.Edit();
        unsaved.put(own, "owl", "ru", typed, DATE, full);
        edited = Files.readString(file);
        Files.writeString(file, "another format");
        fails(() -> unsaved.cancel(own, full));
        Files.writeString(file, edited);
        eq("сова", text(unsaved.find(own, "owl", "ru")));
        eq(2, unsaved.find(own, "owl", "ru").senses.size());
        eq(true, unsaved.retry(own, DATE));
        eq(before, Files.readString(file));

        // Before the edit there was a text the file had not taken: it waits again, whether the edit has been written or not
        for (boolean written : new boolean[] {false, true}) {
            Files.writeString(file, "another format");
            fails(() -> unsaved.put(own, "owl", "ru", "филин", DATE));
            UnsavedTranslations.Edit over = new UnsavedTranslations.Edit();
            if (written) {
                Files.writeString(file, before);
                unsaved.put(own, "owl", "ru", typed, DATE, over);
            } else fails(() -> unsaved.put(own, "owl", "ru", typed, DATE, over));
            eq(written, unsaved.cancel(own, over));
            Files.writeString(file, before);
            eq("филин", text(unsaved.find(own, "owl", "ru")));
            eq(true, unsaved.retry(own, DATE));
            eq("филин", text(own.find("owl", "ru")));
            Files.writeString(file, before);
        }

        // Another card has changed the word since, be it to the same text: that edit is not cancelled, now or later
        for (String other : new String[] {"филин", typed}) {
            UnsavedTranslations.Edit older = new UnsavedTranslations.Edit();
            unsaved.put(own, "owl", "ru", typed, DATE, older);
            unsaved.put(own, "owl", "ru", "филин", DATE);
            unsaved.put(own, "owl", "ru", other, DATE);
            edited = Files.readString(file);
            Files.writeString(file, "another format");
            eq(false, unsaved.cancel(own, older));
            Files.writeString(file, edited);
            eq(false, unsaved.cancel(own, older));
            eq(false, unsaved.retry(own, DATE));
            eq(other, text(own.find("owl", "ru")));
        }

        // The other card was in between: the cancelling goes back to its text
        Files.writeString(file, before);
        UnsavedTranslations.Edit resumed = new UnsavedTranslations.Edit();
        unsaved.put(own, "owl", "ru", "черновик", DATE, resumed);
        unsaved.put(own, "owl", "ru", "филин", DATE);
        unsaved.put(own, "owl", "ru", typed, DATE, resumed);
        eq(true, unsaved.cancel(own, resumed));
        eq("филин", text(own.find("owl", "ru")));

        // An edit over a cancelled one which is still in the file: cancelling both gives the old rows at once
        Files.writeString(file, before);
        UnsavedTranslations.Edit first = new UnsavedTranslations.Edit(), second = new UnsavedTranslations.Edit();
        unsaved.put(own, "owl", "ru", "черновик", DATE, first);
        edited = Files.readString(file);
        Files.writeString(file, "another format");
        fails(() -> unsaved.cancel(own, first));
        Files.writeString(file, edited);
        unsaved.put(own, "owl", "ru", typed, DATE, second);
        eq(true, unsaved.cancel(own, second));
        eq(before, Files.readString(file));
        eq(false, unsaved.retry(own, DATE));

        // The text that waits again after a cancelling can be cancelled in its own card, also when it has been written
        UnsavedTranslations.Edit waiting = new UnsavedTranslations.Edit(), above = new UnsavedTranslations.Edit();
        Files.writeString(file, "another format");
        fails(() -> unsaved.put(own, "owl", "ru", "черновик", DATE, waiting));
        fails(() -> unsaved.put(own, "owl", "ru", typed, DATE, above));
        eq(false, unsaved.cancel(own, above));
        Files.writeString(file, before);
        eq(true, unsaved.retry(own, DATE));
        eq("черновик", text(own.find("owl", "ru")));
        eq(true, unsaved.cancel(own, waiting));
        eq(before, Files.readString(file));

        UnsavedTranslations.Edit deleted = new UnsavedTranslations.Edit();
        unsaved.put(own, "owl", "ru", typed, DATE, deleted);
        unsaved.remove(own, "owl", "ru");
        eq(false, unsaved.cancel(own, deleted));
        eq(null, unsaved.find(own, "owl", "ru"));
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
