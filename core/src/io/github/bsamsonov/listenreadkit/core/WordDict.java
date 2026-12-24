package io.github.bsamsonov.listenreadkit.core;

import io.github.bsamsonov.listenreadkit.core.Lemmatizer.Candidate;
import io.github.bsamsonov.listenreadkit.core.Lemmatizer.Kind;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class WordDict {
    public static final class Sense {
        public final String pos;
        public final String gloss;
        public final String translations;

        /** A sense with non-null fields; use empty strings for an unknown part of speech or gloss. */
        public Sense(String pos, String gloss, String translations) {
            this.pos = pos;
            this.gloss = gloss;
            this.translations = translations;
        }
    }

    /** One headword with all its senses. */
    public static final class Entry {
        public final String headword;
        public final List<Sense> senses;

        /** Creates an entry with a non-null headword and an immutable copy of the senses in their given order. */
        public Entry(String headword, List<Sense> senses) {
            this.headword = headword;
            this.senses = List.of(senses.toArray(new Sense[0]));
        }
    }

    /** A translation as a single untagged sense, or null if there is no text to save. */
    public static Entry translated(String word, String translation) {
        if (word == null || translation == null) return null;
        String headword = word.trim();
        String line = translation.replaceAll("[\\s\\h\\v]+", " ").trim();
        if (headword.isEmpty() || line.isEmpty()) return null;
        return new Entry(headword, List.of(new Sense("", "", line)));
    }

    /** Forms which a story uses far more often than the word of the same spelling (found: to establish; eyes: slang in Ukrainian). */
    private static final Set<String> BASE_FIRST = Set.of("bore", "eyes", "fell", "felt", "found", "going", "lay", "rose", "saw", "spoke",
            "stole", "wove");

    private final ByteBuffer data;
    private final String negation;

    /** The file is mapped, not read: a card makes dozens of searches, and 10 MB do not belong on the heap. */
    public WordDict(File tsv) throws IOException {
        this(tsv, "\u043d\u0435: ");
    }

    public WordDict(File tsv, String negation) throws IOException {
        this.negation = negation;
        try (FileChannel channel = FileChannel.open(tsv.toPath(), StandardOpenOption.READ)) {
            data = channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size());
        }
    }

    /**
     * The word as written first, then its base forms; a form of a verb brings the verb senses to the front.
     * A single word with un- which is not in the dictionary is made of the one without it, every translation negated.
     */
    public List<Entry> lookup(String word) throws IOException {
        return lookup(word, false);
    }

    /** {@code name}: the word is a name in its text ({@link Words#isName}), so no translation is made up with un-. */
    public List<Entry> lookup(String word, boolean name) throws IOException {
        String normalized = Lemmatizer.normalize(word);
        List<Entry> entries = candidates(normalized, true);
        boolean negatable = !name && normalized.indexOf(' ') < 0;
        // Some keys end with a point (etc., et al.), which normalize removes from the query.
        if (entries.isEmpty() && !normalized.isEmpty())
            addEntries(normalized + ".", Kind.EXACT, true, false, entries);
        if (entries.isEmpty() && negatable) entries = negated(normalized, true);
        // WikDict often lacks the verb or the adjective: seated finds only the noun seat, regarded only the noun regard.
        // A stem of another part of speech is still better than nothing, and the word itself is not in the dictionary.
        if (entries.isEmpty()) entries = candidates(normalized, false);
        if (entries.isEmpty() && negatable) entries = negated(normalized, false);
        // Last: an untagged capitalized stem, the only one an acronym plural has (TVs: TV).
        if (entries.isEmpty()) entries = candidates(normalized, null);
        if (entries.isEmpty() && negatable) entries = respelled(normalized);
        return entries;
    }

    /** Words and names on -in which are no form of a verb: a small dictionary may lack raisin and have raise. */
    private static final Set<String> NOT_SPOKEN = Set.of(("armin aspirin baldwin barin basin bobbin buskin calvin carlin casein "
            + "caulkin cumin cummin darin dentin dubin dustin fluorescein gamin gratin griffin heroin jerkin leggin login marin marlin "
            + "melvin mixin muffin noggin panin parkin plugin puffin purlin putin raisin rankin ravin resin robbin robin rubin satin "
            + "savin seisin spongin stalin statin tannin").split(" "));

    /** The word in its other spelling, or in full where the book writes it as spoken (lookin'); the entry has the common form. */
    private List<Entry> respelled(String word) throws IOException {
        String full = word.length() > 4 && word.endsWith("in") && !NOT_SPOKEN.contains(word) ? word + "g" : null;
        if (full != null) {
            List<Entry> entries = new ArrayList<>();
            // Elfin is no form of elf: only a verb has this ending, or the word itself is there (something).
            for (Entry e : candidates(full, true)) {
                if (e.headword.equals(full) || e.senses.stream().anyMatch(s -> s.pos.equals("verb"))) entries.add(e);
            }
            if (!entries.isEmpty()) return entries;
        }
        for (String other : Lemmatizer.otherSpellings(word)) {
            List<Entry> entries = candidates(other, true);
            if (entries.isEmpty()) entries = candidates(other, false);
            if (!entries.isEmpty()) return entries;
        }
        return List.of();
    }

    /**
     * Whether every Cyrillic word of {@code text} stands in the translations of this dictionary. It reads the whole file,
     * so it is for a rare question and not for the main thread.
     */
    boolean translatesInto(String text) {
        boolean any = false;
        for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{IsCyrillic}]+")) {
            if (word.isEmpty()) continue;
            any = true;
            if (!containsWord(word.getBytes(StandardCharsets.UTF_8))) return false;
        }
        return any;
    }

    /** Between two marks of ASCII; the letters around a Cyrillic word are never of ASCII there. */
    private boolean containsWord(byte[] word) {
        for (int i = 1, last = data.limit() - word.length; i < last; i++) {
            if (data.get(i) != word[0] || data.get(i - 1) < 0 || data.get(i + word.length) < 0) continue;
            int n = 1;
            while (n < word.length && data.get(i + n) == word[n]) n++;
            if (n == word.length) return true;
        }
        return false;
    }

    /**
     * {@code strict}: a stem keeps only the senses of a part of speech its form can come from; false: any part of speech but
     * untagged capitalized headwords; null: anything.
     */
    private List<Entry> candidates(String normalized, Boolean strict) throws IOException {
        List<Entry> entries = new ArrayList<>();
        for (Candidate candidate : Lemmatizer.inflectionCandidates(normalized)) {
            addEntries(candidate.key(), candidate.kind(), strict, Lemmatizer.isVerbForm(normalized, candidate.key()), entries);
        }
        if (BASE_FIRST.contains(normalized) && entries.size() > 1) {
            entries.sort(Comparator.comparing(e -> e.headword.equalsIgnoreCase(normalized)));
        }
        return entries;
    }

    /** One entry under the word as written: there is no "unfly" for unflown. */
    private List<Entry> negated(String word, boolean strict) throws IOException {
        if (!word.startsWith("un") || word.length() <= 3) return List.of();
        String base = word.substring(2);
        List<Sense> senses = new ArrayList<>();
        for (Candidate candidate : Lemmatizer.inflectionCandidates(base)) {
            List<Entry> positive = new ArrayList<>();
            Kind kind = candidate.kind() == Kind.EXACT ? Kind.NEGATED : candidate.kind();
            addEntries(candidate.key(), kind, strict, false, positive);
            boolean participle = Lemmatizer.isVerbForm(base, candidate.key());
            positive.stream().flatMap(e -> e.senses.stream())
                    .sorted(Comparator.comparing(s -> !participle || s.pos.equals("adjective") ? 0 : s.pos.equals("verb") ? 1 : 2))
                    .forEach(s -> senses.add(new Sense(s.pos, s.gloss.isEmpty() ? "" : "not: " + s.gloss, negation + s.translations)));
        }
        return senses.isEmpty() ? List.of() : List.of(new Entry(word, senses));
    }

    private void addEntries(String key, Kind kind, Boolean strict, boolean verbsFirst, List<Entry> entries) throws IOException {
        byte[] wanted = key.getBytes(StandardCharsets.UTF_8);
        Map<String, List<Sense>> byHeadword = new LinkedHashMap<>();
        for (int start = lowerBound(wanted); start < data.limit() && compareKey(start, wanted) == 0; ) {
            int end = lineEnd(start);
            byte[] line = new byte[end - start];
            for (int i = 0; i < line.length; i++) line[i] = data.get(start + i);
            String[] fields = new String(line, StandardCharsets.UTF_8).split("\t", 5);
            if (fields.length != 5) throw new IOException("Invalid dictionary row for " + key);
            String pos = correctedPos(key, fields[2], fields[3]);
            if (compatible(kind, pos, !fields[1].toLowerCase(Locale.ROOT).equals(fields[1]), strict)) {
                byHeadword.computeIfAbsent(fields[1], unused -> new ArrayList<>())
                        .add(new Sense(pos, fields[3], fields[4]));
            }
            start = end + 1;
        }
        byHeadword.forEach((headword, senses) -> {
            if (verbsFirst) senses.sort(Comparator.comparing(s -> !s.pos.equals("verb")));   // stable
            if (FUNCTION_FIRST.contains(headword)) senses.sort(Comparator.comparing(s -> !FUNCTION.contains(s.pos)));   // stable too
            entries.add(new Entry(headword, senses));
        });
    }

    /**
     * Words the dictionary starts with a rare sense: "or" is gold in heraldry there, "mine" a pit.
     * Their everyday senses go first.
     */
    private static final Set<String> FUNCTION_FIRST = Set.of("any", "either", "midst", "mine", "neither", "or", "though", "whence",
            "whenever", "wherever");
    private static final Set<String> FUNCTION = Set.of("conjunction", "determiner", "preposition", "pronoun");

    /**
     * {@code capitalized}: the headword has capitals, as names, languages and acronyms do. {@code strict}: false for the
     * fallback, which takes a stem of any part of speech.
     */
    private static boolean compatible(Kind kind, String pos, boolean capitalized, Boolean strict) {
        // The word itself and its forms with a clitic (elizabeth's, daisy'll): names included.
        if (kind == Kind.EXACT || kind == Kind.APOSTROPHE) return true;
        // A name is no stem of a common word (seated is not Seat), not even in the last fallback.
        if (pos.equals("proper_noun")) return false;
        if (strict == null) return true;
        // An untagged Sally or Slope is a name or a slur, not the stem of sallied or sloped: not even in the fallback.
        if (pos.isEmpty()) return !capitalized;
        if (!strict) return true;
        return switch (kind) {
            case PLURAL -> pos.equals("noun") || pos.equals("verb") || pos.equals("numeral");
            case PAST, PROGRESSIVE, PARTICIPLE_ADVERB -> pos.equals("verb") || pos.equals("adjective");
            case COMPARATIVE, SUPERLATIVE -> pos.equals("adjective") || pos.equals("adverb");
            case ADVERB -> pos.equals("adjective");
            case MAN_PLURAL, NOUN_SPELLING -> pos.equals("noun");
            case OUR_SPELLING -> pos.equals("noun") || pos.equals("verb");
            case VERB_SPELLING -> pos.equals("verb");
            case ADVERB_SPELLING -> pos.equals("adverb") || pos.equals("preposition");
            case FORWARDS -> pos.equals("adverb") || pos.equals("noun") || pos.equals("verb");
            case TOE_ADJECTIVE -> pos.equals("verb") || pos.equals("adjective") || pos.equals("noun");
            default -> true;
        };
    }

    /** Disambiguate a few demonstrably mistagged WikDict senses for derived forms. */
    private static String correctedPos(String key, String pos, String gloss) {
        // WikDict tags every sense of lead as a noun; the guiding ones are verbs (led), "to cover with lead" is leaded.
        if (key.equals("lead") && pos.equals("noun") && !gloss.contains("with lead") && (gloss.isEmpty()
                || gloss.startsWith("to ") || gloss.startsWith("intransitive:") || gloss.startsWith("draw or direct")
                || gloss.startsWith("go or be in advance") || gloss.startsWith("guide or conduct"))) {
            return "verb";
        }
        if (pos.equals("noun") && (key.equals("work") || key.equals("race"))
                && (gloss.startsWith("to ") || gloss.startsWith("transitive:") || gloss.startsWith("intransitive:"))) {
            return "verb";
        }
        if (key.equals("slender") && pos.equals("verb") && gloss.equals("thin")
                || key.equals("vile") && pos.equals("noun") && gloss.equals("morally low")) return "adjective";
        return pos;
    }

    /** Start of the first line whose key is not less than {@code key}, or the end of the file. */
    private int lowerBound(byte[] key) throws IOException {
        int low = 0;
        int high = data.limit();
        while (low < high) {
            int start = low + (high - low) / 2;
            while (start > low && data.get(start - 1) != '\n') start--;
            if (compareKey(start, key) < 0) low = Math.min(lineEnd(start) + 1, high);
            else high = start;
        }
        return low;
    }

    /** The key of the line at {@code start} against {@code key}, as unsigned bytes: the order of the file. */
    private int compareKey(int start, byte[] key) throws IOException {
        for (int i = 0; ; i++) {
            if (start + i >= data.limit() || data.get(start + i) == '\n') throw new IOException("Invalid dictionary row");
            byte b = data.get(start + i);
            if (b == '\t') return i == key.length ? 0 : -1;
            if (i == key.length) return 1;
            if (b != key[i]) return Byte.toUnsignedInt(b) - Byte.toUnsignedInt(key[i]);
        }
    }

    private int lineEnd(int start) {
        int end = start;
        while (end < data.limit() && data.get(end) != '\n') end++;
        return end;
    }
}
