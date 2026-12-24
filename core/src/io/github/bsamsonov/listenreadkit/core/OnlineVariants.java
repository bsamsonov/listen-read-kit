package io.github.bsamsonov.listenreadkit.core;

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

    private OnlineVariants() {}

    /** The translations of {@code word} which {@code dict}, the dictionary of {@code lang}, does not contradict. Not for the main thread. */
    public static List<String> plausible(String word, String lang, List<Match> matches, WordDict dict) {
        return plausible(word, lang, matches, dict::translatesInto);
    }

    /**
     * Up to {@link #LIMIT} translations, the machine's first; empty if there is no plausible one. {@code known} says whether
     * the dictionary uses a text in its translations: it tells a real cognate from a word copied in Cyrillic letters.
     * A line of the memory needs support, as anybody could have put it there (pre: "a naked teenager"): a translation of the
     * machine beside it if it is as short as the word, another line which says the same, or the same sound.
     */
    static List<String> plausible(String word, String lang, List<Match> matches, Predicate<String> known) {
        String wanted = plain(word);
        List<String> found = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<String> memory = new ArrayList<>();
        Map<String, Integer> times = new HashMap<>();
        for (Match m : matches) {
            if (m.translation() == null || m.segment() == null) continue;
            if (!plain(m.segment()).equals(wanted)) continue;   // the memory also gives similar words
            String text = clean(m);
            if (text == null || !translated(wanted, text, lang, known)) continue;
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
                    || times.get(lower) > 1 || CYRILLIC.contains(lang) && sameSound(wanted, lower);
            if (supported && seen.add(lower)) found.add(text);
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
        if (lower.codePoints().anyMatch(c -> Character.isLetter(c) && Character.UnicodeScript.of(c) != Character.UnicodeScript.CYRILLIC)) return false;
        return !sameSound(word, lower) || known.test(lower);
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
