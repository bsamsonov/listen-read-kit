package io.github.bsamsonov.listenreadkit.core;

import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

final class DictVersionTest {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("dict-version-test");
        Path file = dir.resolve("dict.tsv"), next = dir.resolve("next.tsv");
        try {
            Files.writeString(file, "old");
            Files.setLastModifiedTime(file, FileTime.fromMillis(1234567890000L));
            DictVersion before = DictVersion.read("de", "1", file.toFile());
            eq(before, DictVersion.read("de", "1", file.toFile()));
            eq(false, before.equals(DictVersion.read("fr", "1", file.toFile())));
            eq(false, before.equals(DictVersion.read("de", "2", file.toFile())));

            Files.writeString(next, "new");
            Files.setLastModifiedTime(next, before.modified());
            eq(false, before.equals(DictVersion.read("de", "1", next.toFile())));
            Files.move(next, file, REPLACE_EXISTING);
            // Same language, version, path, size and timestamp, but a new file.
            DictVersion after = DictVersion.read("de", "1", file.toFile());
            eq(before.modified(), after.modified());
            eq(before.size(), after.size());
            eq(false, before.equals(after));
            Files.delete(file);
            try {
                DictVersion.read("de", "1", file.toFile());
                throw new AssertionError("Deleted dictionary still has a version");
            } catch (NoSuchFileException expected) {}
        } finally {
            Files.deleteIfExists(next);
            Files.deleteIfExists(file);
            Files.delete(dir);
        }
        System.out.println("DictVersionTest: OK");
    }
}
