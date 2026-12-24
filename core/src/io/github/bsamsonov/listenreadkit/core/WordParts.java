package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The parts of a word which the dictionary lacks: shirt and -less for shirtless, calorie and starve for calorie-starved.
 * They help to guess the meaning and are not its translation. Two words written as one (floodlights) are not split:
 * a third of such guesses mislead.
 */
@Internal
public final class WordParts {
    /** Either a word of the dictionary with its first senses, or an affix as {@code -less} or {@code over-}; the other is null. */
    public record Part(String affix, WordDict.Entry entry) {}

    /** Both sides of a verb: unsurvivable is not "unsurvive". */
    public static final String UN_ABLE = "un-\u2026-able";
    /** Every affix {@link #of} can give, for the texts which explain them. */
    public static final List<String> AFFIXES = List.of("-less", "-ness", "-ful", "-like", "-ish", "-ward", "-wide", "-able", "-er",
            UN_ABLE, "anti-", "dis-", "inter-", "micro-", "mid-", "mis-", "non-", "over-", "post-", "pre-", "re-", "semi-",
            "super-", "ultra-", "under-");

    private static final int SENSES = 3;
    /** The ending as written and the affix which explains it. */
    private static final Map<String, String> SUFFIXES = new LinkedHashMap<>();
    private static final List<String> PREFIXES = new ArrayList<>();
    static {
        SUFFIXES.put("wards", "-ward");
        SUFFIXES.put("ers", "-er");
        for (String affix : AFFIXES) {
            if (affix.equals(UN_ABLE)) continue;
            if (affix.startsWith("-")) SUFFIXES.put(affix.substring(1), affix);
            else PREFIXES.add(affix.substring(0, affix.length() - 1));
        }
    }
    /** Small words inside a hyphenated one: they stay in the title and need no senses. */
    private static final Set<String> SMALL = Set.of("a", "an", "and", "at", "by", "for", "in", "of", "off", "on", "or", "out", "the",
            "to", "up");
    /** The parts are there and say something else. */
    private static final Set<String> NOT_PARTS = Set.of("midwife", "midwives", "midwifery");

    private WordParts() {}

    /** The parts in their order, empty if the word cannot be split honestly. Call it after a miss of the dictionary. */
    public static List<Part> of(WordDict dict, String word) throws IOException {
        String w = Lemmatizer.normalize(word);
        // Two words with a dash or the end of a line between them are a phrase.
        if (!w.matches("[\\p{L}\\p{M}'-]+") || NOT_PARTS.contains(w)) return List.of();
        if (w.indexOf('-') >= 0) return hyphenated(dict, w);
        if (w.startsWith("un") && w.endsWith("able") && w.length() > 8) {
            WordDict.Entry verb = stem(dict, w.substring(2, w.length() - 4), "verb");
            if (verb != null) return List.of(new Part(null, verb), new Part(UN_ABLE, null));
        }
        for (Map.Entry<String, String> suffix : SUFFIXES.entrySet()) {
            if (!w.endsWith(suffix.getKey())) continue;
            String base = w.substring(0, w.length() - suffix.getKey().length());
            boolean verb = suffix.getValue().equals("-able") || suffix.getValue().equals("-er");
            WordDict.Entry entry = stem(dict, base, verb ? "verb" : null);
            if (entry != null) return List.of(new Part(null, entry), new Part(suffix.getValue(), null));
        }
        for (String prefix : PREFIXES) {
            if (!w.startsWith(prefix) || w.length() - prefix.length() < 4) continue;
            // Dismissive is not made of missive, nor is realmost made of almost.
            String[] pos = prefix.equals("re") ? new String[]{"verb"} : prefix.equals("dis") ? new String[]{"verb", "adjective"} : null;
            WordDict.Entry entry = entry(dict, w.substring(prefix.length()), pos);
            if (entry != null) return List.of(new Part(prefix + "-", null), new Part(null, entry));
        }
        return List.of();
    }

    private static List<Part> hyphenated(WordDict dict, String word) throws IOException {
        List<Part> parts = new ArrayList<>();
        boolean any = false, again = false;
        String[] pieces = word.split("-");
        for (int i = 0; i < pieces.length; i++) {
            if (i == 0 && PREFIXES.contains(pieces[i])) {
                parts.add(new Part(pieces[i] + "-", null));
                continue;
            }
            if (i > 0 && SMALL.contains(pieces[i])) continue;
            WordDict.Entry entry = entry(dict, pieces[i], null);
            if (entry == null) return List.of();   // half of a word explains nothing
            if (parts.stream().anyMatch(p -> p.entry() != null && p.entry().headword.equals(entry.headword))) {
                again = true;   // ship-to-ship
                continue;
            }
            parts.add(new Part(null, entry));
            any = true;
        }
        return any && (parts.size() > 1 || again) ? parts : List.of();
    }

    /** The word before a suffix: happi(ness) is happy, recycl(able) recycle, stopp(able) stop. */
    private static WordDict.Entry stem(WordDict dict, String base, String pos) throws IOException {
        int n = base.length();
        if (n < 3) return null;
        List<String> forms = new ArrayList<>(List.of(base));
        if (base.endsWith("i")) forms.add(base.substring(0, n - 1) + "y");
        if (pos != null) forms.add(base + "e");
        if (n > 3 && base.charAt(n - 1) == base.charAt(n - 2)) forms.add(base.substring(0, n - 1));
        for (String form : forms) {
            if (form.length() < 4 && pos != null) continue;   // two letters and a guess
            WordDict.Entry entry = entry(dict, form, pos == null ? null : new String[]{pos});
            if (entry != null) return entry;
        }
        return null;
    }

    /** The first common word found, with its first senses; {@code pos}: only such senses, null for any. */
    private static WordDict.Entry entry(WordDict dict, String word, String[] pos) throws IOException {
        if (word.length() < 2) return null;
        for (WordDict.Entry e : dict.lookup(word, true)) {
            if (!e.headword.equals(e.headword.toLowerCase(java.util.Locale.ROOT))) continue;   // a name or an acronym
            List<WordDict.Sense> senses = new ArrayList<>();
            for (WordDict.Sense s : e.senses) {
                if (senses.size() < SENSES && (pos == null || List.of(pos).contains(s.pos))) senses.add(s);
            }
            if (!senses.isEmpty()) return new WordDict.Entry(e.headword, senses);
        }
        return null;
    }
}
