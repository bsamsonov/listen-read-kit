package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Chooses the plausible translations of one word among what a translation memory answers. Such a service answers always:
 * for a word it does not know it gives back the word, the word in the letters of the other language, or a line of somebody's
 * document. The rules need no model and cannot tell a plausible mistake.
 */
@Internal
public final class OnlineVariants {
    /** One line of the answer; {@code machine}: made by machine translation and not taken from the memory. */
    public record Match(String segment, String translation, boolean machine) {}

    public static final int LIMIT = 5;
    /** From here on a translation is the same word in other letters: guzzlas and its Russian copy have 0.9. */
    static final double SAME_WORD = 0.7;
    private static final int LONGEST = 60;
    private static final Pattern MARKUP = Pattern.compile("[<>{}@_|=\\\\]|https?:|&\\w+;");
    /** Languages in Cyrillic letters: a Latin letter there means that the word was not translated. */
    private static final Set<String> CYRILLIC = Set.of("ru", "uk");

    /** The shortest beginning by which two forms of a word are taken for one. */
    private static final int STEM = 5;
    /** A shorter word or answer is an abbreviation of anything. */
    private static final int SHORTEST_DOUBTFUL = 4;
    private static final int DOUBTFUL_LIMIT = 3;
    /** What the memory must not say about an innocent word. The dictionary gives these words in its language. */
    private static final List<String> RUDE = List.of("anus", "arse", "bitch", "boob", "cock", "cunt", "dick", "erotic", "faggot", "fuck",
            "naked", "nude", "orgasm", "penis", "porn", "pornography", "prostitute", "pussy", "sex", "sexual", "shit", "slut", "tits",
            "vagina", "wank", "whore");

    /** What the rules ask the dictionary. */
    interface Known {
        /** Whether the dictionary uses the text in its translations. */
        boolean text(String text);
        /** The translations of the word itself or of its base form, a line for each sense; empty if there is none. */
        default List<String> of(String word) { return List.of(); }
        /** Whether a line of the memory is indecent. */
        default boolean rude(String text) { return false; }
    }

    private OnlineVariants() {}

    /** The translations of {@code word} which {@code dict}, the dictionary of {@code lang}, does not contradict. Not for the main thread. */
    public static List<String> plausible(String word, String lang, List<Match> matches, WordDict dict) {
        return plausible(word, lang, matches, known(dict));
    }

    /**
     * When there is nothing {@link #plausible}: single lines of the memory which look like a translation, though nothing supports
     * them. Two of three are right, so the reader must see that nobody has checked them. Not for the main thread.
     */
    public static List<String> doubtful(String word, String lang, List<Match> matches, WordDict dict) {
        return doubtful(word, lang, matches, known(dict));
    }

    private static Known known(WordDict dict) {
        return new Known() {
            private Set<String> rude;

            @Override public boolean text(String text) { return dict.translatesInto(text); }

            @Override public List<String> of(String word) {
                try {
                    List<String> lines = new ArrayList<>();
                    // As a name: a word made up with un- is no evidence.
                    for (WordDict.Entry e : dict.lookup(word, true)) {
                        for (WordDict.Sense s : e.senses) lines.add(s.translations);
                    }
                    return lines;
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }

            @Override public boolean rude(String text) {
                if (rude == null) {
                    rude = new HashSet<>();
                    for (String word : RUDE) {
                        for (String line : of(word)) {
                            for (String one : line.split("[,;]")) if (tokens(one).size() == 1) rude.addAll(tokens(one));
                        }
                    }
                }
                return tokens(text).stream().anyMatch(t -> rude.stream().anyMatch(r -> r.equals(t) || sameStem(r, t) && 3 * common(r, t) >= 2 * Math.max(r.length(), t.length())));
            }
        };
    }

    static List<String> doubtful(String word, String lang, List<Match> matches, Known known) {
        String wanted = plain(word);
        Map<String, String> found = new LinkedHashMap<>();
        if (wanted.length() < SHORTEST_DOUBTFUL) return List.of();
        for (Match m : matches) {
            if (m.machine() || m.translation() == null || m.segment() == null || !plain(m.segment()).equals(wanted)) continue;
            String text = clean(m);
            if (text == null || text.indexOf(' ') >= 0 || !translated(wanted, text, lang, known::text)) continue;
            String lower = text.toLowerCase(Locale.ROOT);
            if (found.size() < DOUBTFUL_LIMIT && text.length() >= SHORTEST_DOUBTFUL && known.text(lower) && !known.rude(lower)) found.putIfAbsent(lower, text);
        }
        return List.copyOf(found.values());
    }

    /**
     * Up to {@link #LIMIT} translations, the machine's first; empty if there is no plausible one. {@code known} says whether
     * the dictionary uses a text in its translations: it tells a real cognate from a word copied in Cyrillic letters.
     * A line of the memory needs support, as anybody could have put it there (pre: "a naked teenager"): a translation of the
     * machine beside it if it is as short as the word, another line which says the same or uses the same stem for the word, or
     * the same sound. A word copied in Cyrillic letters is a translation also if people write so in the lines of the memory, or
     * if a part of the word has its translation there (protomolecule: molecule).
     */
    static List<String> plausible(String word, String lang, List<Match> matches, Known known) {
        String wanted = plain(word);
        List<String> found = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<String> memory = new ArrayList<>();
        Map<String, Integer> times = new HashMap<>();
        for (Match m : matches) {
            if (m.translation() == null || m.segment() == null) continue;
            if (!plain(m.segment()).equals(wanted)) continue;   // the memory also gives similar words
            String text = clean(m);
            if (text == null) continue;
            if (!translated(wanted, text, lang, known::text)
                    && !(m.machine() && CYRILLIC.contains(lang) && cyrillic(text) && (written(wanted, text, matches) || inParts(wanted, text, known)))) continue;
            if (!m.machine()) {
                memory.add(text);
                times.merge(text.toLowerCase(Locale.ROOT), 1, Integer::sum);
            } else if (seen.add(text.toLowerCase(Locale.ROOT))) found.add(text);
        }
        boolean machine = !found.isEmpty();
        for (String text : memory) {
            String lower = text.toLowerCase(Locale.ROOT);
            // A text of the same sound has already been found in the dictionary.
            boolean supported = machine && lower.split(" ").length <= letters(wanted).split(" ").length
                    || times.get(lower) > 1 || CYRILLIC.contains(lang) && (sameSound(wanted, lower) || echoed(wanted, text, matches));
            if (supported && !known.rude(lower) && seen.add(lower)) found.add(text);
        }
        return found.size() > LIMIT ? List.copyOf(found.subList(0, LIMIT)) : found;
    }

    /**
     * The translations of a phrase which the reader has selected, the machine's first. A phrase may have names, which keep their
     * sound and even their letters, so only the phrase itself in the answer means that there is no translation. The memory is
     * the last resort: a phrase it knows has no translation of the machine beside it.
     */
    public static List<String> ofPhrase(String phrase, String lang, List<Match> matches) {
        String wanted = plain(phrase);
        Map<String, String> machine = new LinkedHashMap<>(), memory = new LinkedHashMap<>();
        for (Match m : matches) {
            if (m.translation() == null || m.segment() == null || !plain(m.segment()).equals(wanted)) continue;
            String text = m.translation().replaceAll("[\\s\\h\\v]+", " ").trim();
            String lower = text.toLowerCase(Locale.ROOT);
            if (text.isEmpty() || text.length() > 60 + 3 * phrase.length() || MARKUP.matcher(text).find()
                    || letters(plain(lower)).equals(letters(wanted))) continue;
            if (text.codePoints().noneMatch(c -> Character.isLetter(c) && (!CYRILLIC.contains(lang)
                    || Character.UnicodeScript.of(c) == Character.UnicodeScript.CYRILLIC))) continue;
            (m.machine() ? machine : memory).putIfAbsent(lower, text);
        }
        List<String> found = new ArrayList<>((machine.isEmpty() ? memory : machine).values());
        return found.size() > LIMIT ? List.copyOf(found.subList(0, LIMIT)) : found;
    }

    /** Whether another line of the memory which has the word uses the same stem as {@code text}. */
    private static boolean echoed(String word, String text, List<Match> matches) {
        List<String> own = tokens(text);
        for (Match m : matches) {
            if (!about(word, m)) continue;
            List<String> other = tokens(m.translation());
            if (!other.equals(own) && other.stream().anyMatch(t -> own.stream().anyMatch(o -> sameStem(o, t)))) return true;
        }
        return false;
    }

    /** Whether the memory has a copied word inside a text, and not as a name. */
    private static boolean written(String word, String text, List<Match> matches) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (Match m : matches) {
            if (!about(word, m) || plain(m.segment()).equals(word)) continue;
            for (String t : m.translation().split("[^\\p{L}]+")) {
                if (t.equals(t.toLowerCase(Locale.ROOT)) && sameStem(lower, t)) return true;
            }
        }
        return false;
    }

    private static boolean about(String word, Match m) {
        return !m.machine() && m.translation() != null && m.segment() != null && !MARKUP.matcher(m.translation()).find()
                && (" " + letters(plain(m.segment())) + " ").contains(" " + letters(word) + " ");
    }

    /** Whether the beginning or the end of the word, half of it or more, is a word whose translation is there in {@code text}. */
    private static boolean inParts(String word, String text, Known known) {
        String w = word.endsWith("'s") ? word.substring(0, word.length() - 2) : word, lower = text.toLowerCase(Locale.ROOT);
        for (int n = w.length() - 1; n >= Math.max(STEM, (w.length() + 1) / 2); n--) {
            for (String t : stems(known.of(w.substring(w.length() - n)))) {
                int at = lower.lastIndexOf(t);
                if (at > 0 && lower.length() - at - t.length() <= 3) return true;
            }
            for (String t : stems(known.of(w.substring(0, n)))) if (lower.startsWith(t)) return true;
        }
        return false;
    }

    /** The words of the translations without their endings, those which are long enough to mean something. */
    private static Set<String> stems(List<String> lines) {
        Set<String> stems = new HashSet<>();
        for (String line : lines) {
            for (String t : tokens(line)) {
                String stem = t.replaceAll("[\u0430\u0435\u0438\u0439\u043e\u0443\u044b\u044c\u044f\u0456]{1,2}$", "");
                if (stem.length() >= STEM) stems.add(stem);
            }
        }
        return stems;
    }

    private static List<String> tokens(String text) {
        List<String> tokens = new ArrayList<>();
        for (String t : text.toLowerCase(Locale.ROOT).replace('\u0451', '\u0435').split("[^\\p{L}\\p{M}]+")) if (!t.isEmpty()) tokens.add(t);
        return tokens;
    }

    /** Two forms of a word or two words of one root: the same beginning, half of the shorter one or more. */
    private static boolean sameStem(String a, String b) {
        int n = common(a, b);
        return n >= STEM && 2 * n >= Math.min(a.length(), b.length());
    }

    private static int common(String a, String b) {
        int n = 0;
        while (n < a.length() && n < b.length() && a.charAt(n) == b.charAt(n)) n++;
        return n;
    }

    /** One line without the marks around it, null if it is no translation of a word. */
    private static String clean(Match m) {
        String text = m.translation().replaceAll("[\\s\\h\\v]+", " ").trim();
        // A point which the source does not have ends a shortened word of a table.
        if (!m.machine() && text.endsWith(".") && !m.segment().trim().endsWith(".")) return null;
        text = text.replaceAll("^[^\\p{L}\\p{N}(]+|[^\\p{L}\\p{N})]+$", "");
        if (text.length() > LONGEST || MARKUP.matcher(text).find() || text.codePoints().noneMatch(Character::isLetter)) return null;
        if (text.length() > 3 && text.equals(text.toUpperCase(Locale.ROOT)) && text.indexOf(' ') < 0) return text.toLowerCase(Locale.ROOT);
        return text;
    }

    private static boolean translated(String word, String text, String lang, Predicate<String> known) {
        String lower = text.toLowerCase(Locale.ROOT);
        if (!CYRILLIC.contains(lang)) return !(" " + letters(plain(lower)) + " ").contains(" " + letters(word) + " ");
        if (!cyrillic(lower)) return false;
        return !sameSound(word, lower) || known.test(lower);
    }

    private static boolean cyrillic(String text) {
        return text.codePoints().noneMatch(c -> Character.isLetter(c) && Character.UnicodeScript.of(c) != Character.UnicodeScript.CYRILLIC);
    }

    /** Words with one space between them: a hyphen may be written either way. */
    private static String letters(String text) { return text.replaceAll("[^\\p{L}']+", " ").trim(); }

    private static boolean sameSound(String word, String text) { return similarity(english(word), latin(text)) >= SAME_WORD; }

    private static String plain(String text) {
        return text.toLowerCase(Locale.ROOT).replace('\u2019', '\'').replaceAll("^[\\s\\p{Punct}]+|[\\s\\p{Punct}]+$", "");
    }

    private static final String FROM = "абвгґдеєёжзиіїйклмнопрстуфхцчшщыэюя";
    private static final String TO = "abvggdeeejziiiiklmnoprstufhccssieua";

    /** The sound of Cyrillic letters in a few Latin ones, without doubled letters. */
    private static String latin(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            int i = FROM.indexOf(c);
            if (i >= 0) out.append(TO.charAt(i));
        }
        return out.toString().replaceAll("(.)\\1", "$1");
    }

    /** An English word in the same letters as {@link #latin}. */
    private static String english(String word) {
        String s = word.replaceAll("[^a-z]", "");
        String[] pairs = {"sh", "s", "ch", "c", "ph", "f", "th", "t", "ck", "k", "x", "ks", "w", "v", "y", "i", "q", "k", "oo", "u", "ee", "i"};
        for (int i = 0; i < pairs.length; i += 2) s = s.replace(pairs[i], pairs[i + 1]);
        return s.replaceAll("(.)\\1", "$1");
    }

    /** From 0 to 1 by the longest common subsequence. */
    static double similarity(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        int[] row = new int[b.length() + 1];
        for (int i = 1; i <= a.length(); i++) {
            int before = 0;
            for (int j = 1; j <= b.length(); j++) {
                int above = row[j];
                row[j] = a.charAt(i - 1) == b.charAt(j - 1) ? before + 1 : Math.max(above, row[j - 1]);
                before = above;
            }
        }
        return 2.0 * row[b.length()] / (a.length() + b.length());
    }
}
