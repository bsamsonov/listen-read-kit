package io.github.bsamsonov.listenreadkit.core;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What an online source of translations has answered since the app started, and whether it may be asked. The time is any clock
 * in milliseconds which does not go back. Any thread.
 */
@Internal
public final class OnlineAnswers {
    static final int CAPACITY = 500;
    /** The limit of a free service is for a day, but a phone may get another address much earlier. */
    static final long PAUSE_MS = 60 * 60 * 1000;
    private static final int LONGEST = 40;
    /** The service takes 500 bytes. */
    static final int LONGEST_PHRASE = 400;
    private static final Set<String> REFUSALS = Set.of("403", "429");

    private final Map<String, List<String>> answers = new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, List<String>> eldest) { return size() > CAPACITY; }
    };
    private boolean paused;
    private long pausedUntil;

    /**
     * The word as it is asked, null if it should not be: not a word, or a name, which has no translation and is nobody's
     * business. {@code sentence} is the one around it.
     */
    public static String question(String word, String sentence) {
        String text = word.trim();
        if (text.length() < 2 || text.length() > LONGEST || !text.matches("\\p{L}[\\p{L}'\u2019-]*")) return null;
        // Which of several such words is asked about is not known: a name anywhere keeps them all here.
        for (int at = sentence.indexOf(text); at >= 0; at = sentence.indexOf(text, at + 1)) {
            if (Words.range(sentence, at, at + text.length()).isName()) return null;
        }
        return text.replace('\u2019', '\'').toLowerCase(Locale.ROOT);
    }

    /**
     * A phrase the reader has selected, as it is asked: with its case and names, in one line without the marks around it.
     * Null if it has no letters or is longer than a long sentence.
     */
    public static String phrase(String selected) {
        String text = selected.replaceAll("[\\s\\h\\v]+", " ").replace('\u2019', '\'')
                .replaceAll("^(?:(?![#-])[\\s\\p{P}]|-(?!\\d))+|(?:(?![#%])[\\s\\p{P}])+$", "");
        if (text.getBytes(StandardCharsets.UTF_8).length > LONGEST_PHRASE || text.codePoints().noneMatch(Character::isLetter)) return null;
        return text;
    }

    /** The kept answer, empty if the source has no translation; null if it has not been asked. */
    public synchronized List<String> get(String word, String lang) { return answers.get(lang + "\t" + word); }

    /** An answer of the source, not a failure of the network. */
    public synchronized void put(String word, String lang, List<String> translations) {
        answers.put(lang + "\t" + word, List.copyOf(translations));
    }

    /** Translations nobody has checked, kept beside an empty answer. */
    public synchronized List<String> doubtful(String word, String lang) { return answers.getOrDefault(lang + "?\t" + word, List.of()); }

    public synchronized void putDoubtful(String word, String lang, List<String> translations) {
        if (translations.isEmpty()) answers.remove(lang + "?\t" + word);
        else answers.put(lang + "?\t" + word, List.copyOf(translations));
    }

    /** Whether the source refuses to answer for a while: the status of HTTP, its own one (null if none) and its mark of the limit. */
    public static boolean refused(int http, String status, boolean limitReached) {
        return limitReached || REFUSALS.contains(Integer.toString(http)) || status != null && REFUSALS.contains(status.trim());
    }

    public synchronized void pause(long now) {
        paused = true;
        pausedUntil = now + PAUSE_MS;
    }

    public synchronized boolean isPaused(long now) {
        if (paused && now >= pausedUntil) paused = false;
        return paused;
    }
}
