package io.github.bsamsonov.listenreadkit.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class DownloadsCopyTest {
    private static final String NAME = "words.tsv";
    private static int failures;

    public static void main(String[] args) {
        threeSaves();
        failedSave();
        usersFiles();
        leftover();
        earlierInstall();
        twoKinds();
        unrecorded();
        afterPublishing();

        if (failures == 0) System.out.println("DownloadsCopyTest: OK");
        else System.exit(1);
    }

    private static void threeSaves() {
        for (boolean late : new boolean[]{false, true}) {
            String label = late ? " (numbered when published)" : "";
            Fake fake = new Fake();
            fake.numberedLate = late;
            check("first name" + label, NAME, save(fake, NAME, false, "one"));
            check("second name" + label, NAME, save(fake, NAME, false, "two"));
            check("third name" + label, NAME, save(fake, NAME, false, "three"));
            check("one file after three saves" + label, List.of("words.tsv=three"), fake.listing());
            check("a whole copy at any moment" + label, false, fake.gap);
            check("nothing seen before it is whole" + label, false, fake.early);
            check("nothing recorded for words" + label, Set.of(), fake.recorded);
            check("no errors" + label, List.of(), fake.log);
        }
    }

    private static void failedSave() {
        for (String fault : new String[]{"no entry", "no stream", "write", "write runtime", "close", "publish", "publish throws"}) {
            for (boolean own : new boolean[]{false, true}) {
                Fake fake = new Fake();
                save(fake, NAME, own, "old");
                Set<String> recorded = Set.copyOf(fake.recorded);
                fake.log.clear();
                fake.fault = fault;
                String label = fault + (own ? " (own)" : "");
                check(label + ": answer", null, save(fake, NAME, own, "new"));
                check(label + ": only the old copy", List.of("words.tsv=old"), fake.listing());
                check(label + ": record", recorded, fake.recorded);
                check(label + ": log", List.of("error copy in Downloads"), fake.log);
            }
        }
        Fake fake = new Fake();
        fake.fault = "write, delete throws";
        check("unfinished copy can't be removed: answer", null, save(fake, NAME, true, "new"));
        check("unfinished copy can't be removed: log",
                List.of("error copy in Downloads", "error unfinished copy in Downloads"), fake.log);
        check("unfinished copy can't be removed: still recorded", Set.of("1"), fake.recorded);
    }

    private static void usersFiles() {
        Fake fake = new Fake();
        fake.put("words copy.tsv", "Download/", false);
        fake.put("my words.tsv", "Download/", false);
        fake.put("words.tsv.bak", "Download/", false);
        fake.put("words_tsv", "Download/", false);
        fake.put(NAME, "Download/kept/", false);
        fake.put("words (1).tsv", "Download/", false);
        check("numbered copy is ours: name", NAME, save(fake, NAME, false, "new"));
        // The numbered one was ours, so it goes; the new copy already has the plain name.
        check("renamed, moved and similar files stay", List.of("words copy.tsv=theirs", "my words.tsv=theirs",
                "words.tsv.bak=theirs", "words_tsv=theirs", "kept/words.tsv=theirs", "words.tsv=new"), fake.listing());

        Fake renamed = new Fake();
        save(renamed, NAME, false, "kept");
        renamed.files.get(1).name = "March.tsv";
        save(renamed, NAME, false, "new");
        check("a renamed copy stays", List.of("March.tsv=kept", "words.tsv=new"), renamed.listing());

        Fake plain = new Fake();
        save(plain, "words", false, "old");
        check("name without an extension", "words", save(plain, "words", false, "new"));
        check("name without an extension: one file", List.of("words=new"), plain.listing());
    }

    private static void leftover() {
        Fake fake = new Fake();
        fake.put(NAME, "Download/", false).pending = true;
        check("leftover: name", NAME, save(fake, NAME, false, "new"));
        check("leftover pending copy removed", List.of("words.tsv=new"), fake.listing());
    }

    private static void earlierInstall() {
        // Without a permission such a file is not listed; with one it is, but still can't be deleted.
        for (boolean listed : new boolean[]{false, true}) {
            String label = listed ? "listed foreign file" : "hidden foreign file";
            Fake fake = new Fake();
            fake.put(NAME, "Download/", true);
            fake.showForeign = listed;
            check(label + ": numbered name", "words (1).tsv", save(fake, NAME, false, "one"));
            check(label + ": both there", List.of("words.tsv=theirs", "words (1).tsv=one"), fake.listing());
            check(label + ": name kept", "words (1).tsv", save(fake, NAME, false, "two"));
            check(label + ": stays", List.of("words.tsv=theirs", "words (1).tsv=two"), fake.listing());
        }

        // What couldn't be deleted gives no name to the new copy.
        Fake numbered = new Fake();
        save(numbered, NAME, true, "own"); // takes the plain name and is not a copy of the words
        numbered.put("words (7).tsv", "Download/", true);
        numbered.showForeign = true;
        check("name of a foreign file not taken", "words (1).tsv", save(numbered, NAME, false, "new"));

        Fake bare = new Fake();
        bare.put("words", "Download/", true);
        save(bare, "words", false, "one");
        check("numbered without an extension: name kept", "words (1)", save(bare, "words", false, "two"));
        check("numbered without an extension: one of ours", List.of("words=theirs", "words (1)=two"), bare.listing());

        // The plain name wins over a numbered one, whichever is listed first.
        Fake fake = new Fake();
        fake.put(NAME, "Download/", false);
        fake.put("words (1).tsv", "Download/", false);
        check("plain name preferred", NAME, save(fake, NAME, false, "new"));
        Fake reversed = new Fake();
        reversed.put("words (1).tsv", "Download/", false);
        reversed.put(NAME, "Download/", false);
        check("plain name preferred when listed last", NAME, save(reversed, NAME, false, "new"));
    }

    private static void twoKinds() {
        String[][] names = {{NAME, "own.tsv"}, {NAME, NAME}, {NAME, "words (1).tsv"}, {"words (1).tsv", NAME}};
        for (String[] pair : names) {
            String label = "words as " + pair[0] + ", own as " + pair[1];
            Fake fake = new Fake();
            save(fake, pair[0], false, "w1");
            save(fake, pair[1], true, "o1");
            save(fake, pair[0], false, "w2");
            save(fake, pair[1], true, "o2");
            check(label + ": one of each", List.of("o2", "w2"), fake.texts());
            check(label + ": only own recorded", fake.keysOf("o2"), fake.recorded);
        }
    }

    private static void unrecorded() {
        Fake fake = new Fake();
        save(fake, NAME, true, "old");
        fake.log.clear();
        fake.fault = "record";
        check("not recorded: answer", null, save(fake, NAME, true, "new"));
        check("not recorded: error", List.of("error copy in Downloads"), fake.log);
        check("not recorded: unfinished copy removed", List.of("words.tsv=old"), fake.listing());
        check("not recorded: old record kept", Set.of("1"), fake.recorded);

        // The record is there before anything is written, should the process die.
        Fake written = new Fake();
        DownloadsCopy.export(written, NAME, true, out -> check("recorded before writing", Set.of("1"), written.recorded));
    }

    private static void afterPublishing() {
        Fake fake = new Fake();
        save(fake, NAME, false, "old");
        fake.fault = "delete throws";
        check("old can't be deleted: name of the new copy", "words (1).tsv", save(fake, NAME, false, "new"));
        check("old can't be deleted: both stay", List.of("words.tsv=old", "words (1).tsv=new"), fake.listing());
        check("old can't be deleted: log", List.of("warning old copy in Downloads"), fake.log);

        fake = new Fake();
        save(fake, NAME, false, "old");
        fake.fault = "rename throws";
        check("can't rename: name of the new copy", "words (1).tsv", save(fake, NAME, false, "new"));
        check("can't rename: new copy stays", List.of("words (1).tsv=new"), fake.listing());
        check("can't rename: log", List.of("warning old copy in Downloads"), fake.log);

        fake = new Fake();
        fake.fault = "no name";
        check("name unknown: the requested one", NAME, save(fake, NAME, false, "new"));
    }

    private static String save(Fake fake, String name, boolean own, String text) {
        return DownloadsCopy.export(fake, name, own, out -> {
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            out.write(bytes, 0, 1);
            if (fake.fault.startsWith("write runtime")) throw new IllegalStateException("broken");
            if (fake.fault.startsWith("write")) throw new IOException("disk full");
            out.write(bytes, 1, bytes.length - 1);
        });
    }

    private static void check(String label, Object expected, Object actual) {
        try {
            Assertions.eq(expected, actual);
        } catch (AssertionError e) {
            failures++;
            System.out.println("FAIL " + label + ": " + e.getMessage());
        }
    }

    private static final class File {
        String name, text;
        final String folder;
        final boolean foreign;
        boolean pending;

        File(String name, String folder, boolean foreign) {
            this.name = name;
            this.folder = folder;
            this.foreign = foreign;
        }
    }

    /** Downloads which, as MediaStore, number a taken name and refuse to delete a file of another owner. */
    private static final class Fake implements DownloadsCopy.Downloads<Integer> {
        final Map<Integer, File> files = new LinkedHashMap<>();
        final List<String> log = new ArrayList<>();
        Set<String> recorded = new HashSet<>();
        String fault = "";
        boolean showForeign;
        /** Newer Androids number the name of an unfinished file only when it is published. */
        boolean numberedLate;
        /** True once a file was published before it was written and closed. */
        boolean early;
        /** True once there was a moment without a whole visible copy after the first one. */
        boolean gap;
        private boolean published;
        private int last;

        File put(String name, String folder, boolean foreign) {
            File file = new File(name, folder, foreign);
            file.text = "theirs";
            files.put(++last, file);
            return file;
        }

        List<String> listing() {
            List<String> list = new ArrayList<>();
            for (File f : files.values()) {
                list.add(f.folder.substring("Download/".length()) + f.name + "=" + f.text + (f.pending ? " pending" : ""));
            }
            return list;
        }

        List<String> texts() {
            List<String> list = new ArrayList<>();
            for (File f : files.values()) list.add(f.text);
            list.sort(null);
            return list;
        }

        Set<String> keysOf(String text) {
            Set<String> keys = new HashSet<>();
            files.forEach((k, f) -> { if (text.equals(f.text)) keys.add(k.toString()); });
            return keys;
        }

        private void watch() {
            boolean whole = files.values().stream().anyMatch(f -> !f.pending && f.text != null);
            if (published && !whole) gap = true;
            published |= whole;
        }

        private String free(String name, File self) {
            String folder = self.folder;
            int dot = name.lastIndexOf('.');
            int extension = dot < 0 ? name.length() : dot;
            String free = name;
            for (int n = 1; taken(free, folder, self); n++) {
                free = name.substring(0, extension) + " (" + n + ")" + name.substring(extension);
            }
            return free;
        }

        private boolean taken(String name, String folder, File self) {
            return files.values().stream().anyMatch(f -> f != self && f.folder.equals(folder) && f.name.equals(name));
        }

        @Override public Set<String> ownCopies() {
            return recorded;
        }

        @Override public boolean recordOwnCopies(Set<String> copies) {
            if (fault.equals("record")) return false;
            recorded = new HashSet<>(copies);
            return true;
        }

        @Override public void keepOwnCopies(Set<String> copies) {
            recorded = new HashSet<>(copies);
        }

        @Override public Map<Integer, String> files(String folder) {
            Map<Integer, String> found = new LinkedHashMap<>();
            files.forEach((k, f) -> {
                if (f.folder.equals(folder) && (showForeign || !f.foreign)) found.put(k, f.name);
            });
            return found;
        }

        @Override public Integer create(String name) {
            if (fault.equals("no entry")) return null;
            File file = new File(name, "Download/", false);
            if (!numberedLate) file.name = free(name, file);
            file.pending = true;
            files.put(++last, file);
            watch();
            return last;
        }

        @Override public OutputStream open(Integer key) {
            if (fault.equals("no stream")) return null;
            File file = files.get(key);
            file.text = null;
            watch();
            return new ByteArrayOutputStream() {
                @Override public void close() throws IOException {
                    if (fault.equals("close")) throw new IOException("disk full");
                    file.text = toString(StandardCharsets.UTF_8);
                    watch();
                }
            };
        }

        @Override public boolean publish(Integer key) {
            if (fault.equals("publish throws")) throw new IllegalStateException("refused");
            if (fault.equals("publish")) return false;
            File file = files.get(key);
            if (file.text == null) early = true;
            if (numberedLate) file.name = free(file.name, file);
            file.pending = false;
            watch();
            return true;
        }

        @Override public boolean delete(Integer key) {
            if (fault.endsWith("delete throws")) throw new SecurityException("refused");
            File file = files.get(key);
            if (file == null || file.foreign) return false;
            files.remove(key);
            watch();
            return true;
        }

        @Override public void rename(Integer key, String name) {
            if (fault.equals("rename throws")) throw new SecurityException("refused");
            File file = files.get(key);
            file.name = free(name, file);
            watch();
        }

        @Override public String name(Integer key) {
            File file = files.get(key);
            return fault.equals("no name") || file == null ? null : file.name;
        }

        @Override public void error(String what, Exception e) {
            log.add("error " + what);
        }

        @Override public void warning(String what, Exception e) {
            log.add("warning " + what);
        }
    }
}
