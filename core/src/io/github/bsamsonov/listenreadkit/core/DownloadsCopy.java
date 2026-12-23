package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** The steps of replacing a copy of a file in Downloads; {@link Downloads} is what the system does for them. */
@Internal
public final class DownloadsCopy {
    private DownloadsCopy() {}

    /** As the system names the folder of a file which is directly in Downloads. */
    private static final String FOLDER = "Download/";

    /** Downloads and the record of the own translations copies. {@code K} is what the system knows a file by. */
    public interface Downloads<K> {
        /** The recorded copies of own translations, as {@code toString()} of their keys. */
        Set<String> ownCopies();

        /** Records them before going on; false if that failed. */
        boolean recordOwnCopies(Set<String> copies);

        /** Records them, without waiting. */
        void keepOwnCopies(Set<String> copies);

        /** Our own files of that folder with their names, unfinished ones too. */
        Map<K, String> files(String folder);

        /** A new unfinished file, numbered if the name is taken; null if there is none. */
        K create(String name);

        OutputStream open(K file) throws IOException;

        /** Makes the file seen by other apps; false if that failed. */
        boolean publish(K file);

        /** False if the file is still there. */
        boolean delete(K file);

        void rename(K file, String name);

        /** Null if it can't be told. */
        String name(K file);

        void error(String what, Exception e);

        void warning(String what, Exception e);
    }

    public interface Content {
        void write(OutputStream out) throws IOException;
    }

    /**
     * The old copy goes only when the new one can be seen.
     * Returns the name of the copy, null if there is none.
     */
    public static <K> String export(Downloads<K> downloads, String exportName, boolean ownCopy, Content content) {
        // A numbered copy may have the other export's requested name.
        Set<String> ownCopies = new HashSet<>();
        K copy = null;
        try {
            ownCopies.addAll(downloads.ownCopies());
            Map<K, String> old = earlier(downloads, exportName, ownCopy, ownCopies);
            copy = downloads.create(exportName);
            if (copy == null) throw new IOException("no entry in Downloads");
            if (ownCopy) {
                ownCopies.add(copy.toString());
                if (!downloads.recordOwnCopies(new HashSet<>(ownCopies)))
                    throw new IOException("can't record the own translations copy");
            }
            try (OutputStream out = downloads.open(copy)) {
                if (out == null) throw new IOException("no file in Downloads");
                content.write(out);
            }
            if (!downloads.publish(copy)) throw new IOException("not published in Downloads");
            return replaceOld(downloads, old, copy, exportName, ownCopies);
        } catch (IOException | RuntimeException e) {
            downloads.error("copy in Downloads", e);
            try {
                if (copy != null && downloads.delete(copy)) ownCopies.remove(copy.toString());
            } catch (RuntimeException e2) {
                downloads.error("unfinished copy in Downloads", e2);
            }
            return null;
        } finally {
            if (ownCopy && copy != null) downloads.keepOwnCopies(ownCopies);
        }
    }

    /**
     * The new copy is already there, with "(1)" or "(2)" in its name if the plain one was taken. Then it gets the name
     * of our old copy, so the name stays the same from word to word; a file of an earlier install can't be touched
     * and keeps the plain one. Returns the name in the end.
     */
    private static <K> String replaceOld(Downloads<K> downloads, Map<K, String> old, K copy, String exportName,
                                         Set<String> ownCopies) {
        try {
            String free = null;
            for (Map.Entry<K, String> e : old.entrySet()) {
                if (!downloads.delete(e.getKey())) continue;
                ownCopies.remove(e.getKey().toString());
                if (free == null || e.getValue().equals(exportName)) free = e.getValue();
            }
            if (free != null && !exportName.equals(downloads.name(copy))) downloads.rename(copy, free);
        } catch (RuntimeException e) {
            downloads.warning("old copy in Downloads", e);
        }
        String name = downloads.name(copy);
        return name == null ? exportName : name;
    }

    /**
     * Our earlier copies, unfinished ones too. Without a permission only our own files are found here.
     * A copy the owner has renamed or moved to a folder is his.
     */
    private static <K> Map<K, String> earlier(Downloads<K> downloads, String exportName, boolean ownCopy,
                                              Set<String> ownCopies) {
        int dot = exportName.lastIndexOf('.');
        int extension = dot < 0 ? exportName.length() : dot;
        Pattern copies = Pattern.compile(Pattern.quote(exportName.substring(0, extension))
                + "( \\(\\d+\\))?" + Pattern.quote(exportName.substring(extension)));
        Map<K, String> found = new LinkedHashMap<>();
        for (Map.Entry<K, String> file : downloads.files(FOLDER).entrySet()) {
            String name = file.getValue();
            if (name != null && copies.matcher(name).matches()
                    && ownCopy == ownCopies.contains(file.getKey().toString())) {
                found.put(file.getKey(), name);
            }
        }
        return found;
    }
}
