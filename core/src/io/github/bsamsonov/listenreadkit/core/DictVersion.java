package io.github.bsamsonov.listenreadkit.core;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;

/** The identity of a mapped dictionary, including a file replaced with the same version. */
@Internal
public record DictVersion(String lang, String version, File file, Object key, FileTime modified, long size) {
    public static DictVersion read(String lang, String version, File file) throws IOException {
        BasicFileAttributes a = Files.readAttributes(file.toPath(), BasicFileAttributes.class);
        return new DictVersion(lang, version, file, a.fileKey(), a.lastModifiedTime(), a.size());
    }
}
