package io.github.bsamsonov.listenreadkit.core;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** What was tapped in the text: the word, its sentence, the expressions it may be a part of. */
public final class Words {
    /** A dot after these does not end a sentence. */
    public static final Pattern ABBREVIATION = Pattern.compile("(?:.*\\W)?(?:Mr|Mrs|Ms|Dr|St|Jr|Sr|Prof)\\.\\s*", Pattern.DOTALL);

    public final String text;
    public final int start, end;

    private Words(String text, int start, int end) { this.text = text; this.start = start; this.end = end; }

    /** The word at {@code offset} or right before it (a tap on the last half of a letter); null if none. */
    public static Words at(String text, int offset) {
        if (!inWord(text, offset)) offset--;
        if (!inWord(text, offset)) return null;
        int a = offset, b = offset;
        while (inWord(text, a - 1)) a--;
        while (inWord(text, b)) b++;
        return new Words(text, a, b);
    }

    /**
     * The word a sync map means by {@code offset}: its tokens are split at a hyphen ("well-fed" is "well" at 0 and "fed" at 5),
     * unlike {@link #at}. An offset inside a token gives the token; one outside any word, the next word.
     */
    public static Words heard(String text, int offset) {
        if (offset < 0 || offset >= text.length()) return null;
        int a = offset;
        if (!inWord(text, a)) {
            Words w = next(text, a);
            if (w == null) return null;
            a = w.start;
        }
        if (text.charAt(a) == '-') a++;   // inside a word, so a letter follows
        while (a > 0 && inWord(text, a - 1) && text.charAt(a - 1) != '-') a--;
        int b = a;
        while (inWord(text, b) && text.charAt(b) != '-') b++;
        return b > a ? new Words(text, a, b) : null;
    }

    /**
     * A run of words the reader has selected; {@code start} and {@code end} are edges of words.
     * Throws {@link IndexOutOfBoundsException} for offsets outside the text or an end before the start.
     */
    public static Words range(String text, int start, int end) {
        Objects.checkFromToIndex(start, end, text.length());
        return new Words(text, start, end);
    }

    /** More than one word: a selection, not a tap. */
    public boolean isPhrase() {
        Words first = at(text, start);   // null: the range does not start at a word
        return first != null && first.end < end;
    }

    /** The first word that ends after {@code from}: a word broken by the line may begin before it. */
    public static Words next(String text, int from) {
        for (int i = from; i < text.length(); i++) if (inWord(text, i)) return at(text, i);
        return null;
    }

    /**
     * The same word in a newer version of the text; null if it is gone. Of several such words the one with the same
     * neighbours wins (the second "that" of "that that"), then the nearest to the old place.
     * In a changed text only whole words are found: a part of a hyphenated word, as {@link #heard} gives, is not.
     */
    public Words in(String newer) {
        if (newer.equals(text)) return this;   // a finished phrase; a selected range would not be found word by word
        String wanted = same(word());
        String before = neighbour(before(text, start)), after = neighbour(next(text, end));
        Words best = null;
        int bestScore = -1;
        for (Words w = next(newer, 0); w != null; w = next(newer, w.end)) {
            if (!same(w.word()).equals(wanted)) continue;
            int score = (before.equals(neighbour(before(newer, w.start))) ? 1 : 0)
                    + (after.equals(neighbour(next(newer, w.end))) ? 1 : 0);
            if (score > bestScore || score == bestScore && Math.abs(w.start - start) < Math.abs(best.start - start)) {
                best = w;
                bestScore = score;
            }
        }
        return best;
    }

    public String word() { return text.substring(start, end); }

    /**
     * A capital first letter with a small one after it, not at the start of a sentence or of quoted speech:
     * a name, most likely.
     */
    public boolean isName() {
        String word = word();
        if (word.isEmpty() || !Character.isUpperCase(word.codePointAt(0))
                || word.codePoints().noneMatch(Character::isLowerCase)) return false;
        if (start > 0) {
            char before = text.charAt(start - 1);
            if (before == '“' || before == '‘' || (before == '"' || before == '\'')
                    && (start == 1 || blank(text.charAt(start - 2)))) return false;
        }
        for (int i = sentence()[0]; i < start; i++) if (Character.isLetterOrDigit(text.charAt(i))) return true;
        return false;
    }

    private static boolean blank(char c) { return Character.isWhitespace(c) || Character.isSpaceChar(c); }

    /** A word as a revision of the text may spell it: no case, a typographic apostrophe as a straight one. */
    private static String same(String word) { return word.toLowerCase(Locale.ROOT).replace('\u2019', '\''); }

    private static String neighbour(Words w) { return w == null ? "" : same(w.word()); }

    /** The word that ends before {@code to}, null if none. */
    private static Words before(String text, int to) {
        for (int i = to - 1; i >= 0; i--) if (inWord(text, i)) return at(text, i);
        return null;
    }

    /**
     * The text without white space around it, as the kit compares names and words. {@code String.strip} does the same, but
     * Android has it since version 13 only.
     */
    public static String strip(String text) { return Whitespace.strip(text); }

    public static boolean isEnglish(String language) { return language.regionMatches(true, 0, "en", 0, 2); }

    public static boolean canTranslate(String language, String word) {
        if (!language.isEmpty()) return isEnglish(language);
        // Older transcripts have no language tag, so keep their script-based behavior.
        return word.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.LATIN);
    }

    /** Start and end of the sentence, without spaces around. */
    public int[] sentence() {
        BreakIterator it = BreakIterator.getSentenceInstance(Locale.US);
        it.setText(text);
        int a = 0;
        int b = text.length();
        for (int i = it.next(); i != BreakIterator.DONE; i = it.next()) {
            if (i < text.length() && ABBREVIATION.matcher(text.substring(a, i)).matches()) continue;
            if (i >= end) { b = i; break; }
            if (i <= start) a = i;
        }
        while (a < start && Character.isWhitespace(text.charAt(a))) a++;
        while (b > end && Character.isWhitespace(text.charAt(b - 1))) b--;
        return new int[]{a, b};
    }

    /**
     * A selected phrase is the only expression: itself, then with the base forms of its first word.
     * For a single word: two and three words in a row with the tapped one among them, the longer first; the first word also in its
     * base forms: "gave up" gives "give up". Words with a punctuation mark between them don't make an expression.
     */
    public List<String> expressions() {
        if (isPhrase()) return phrase();
        List<String> line = new ArrayList<>();
        int tapped = 0;
        for (int i = start; ; tapped++) {                // up to two words before
            int b = i - 1;
            while (b >= 0 && text.charAt(b) == ' ') b--;
            if (tapped == 2 || b == i - 1 || !inWord(text, b)) break;
            int a = b;
            while (inWord(text, a - 1)) a--;
            line.add(0, text.substring(a, b + 1));
            i = a;
        }
        line.add(word());
        for (int i = end, n = 0; n < 2; n++) {           // up to two words after
            int a = i;
            while (a < text.length() && text.charAt(a) == ' ') a++;
            if (a == i || !inWord(text, a)) break;
            int b = a;
            while (inWord(text, b)) b++;
            line.add(text.substring(a, b));
            i = b;
        }
        List<String> out = new ArrayList<>();
        for (int size = 3; size >= 2; size--) {
            for (int from = Math.max(0, tapped - size + 1); from <= tapped && from + size <= line.size(); from++) {
                String rest = " " + String.join(" ", line.subList(from + 1, from + size)).toLowerCase(Locale.ROOT);
                for (String first : Lemmatizer.candidates(line.get(from))) {
                    if (!out.contains(first + rest)) out.add(first + rest);
                }
            }
        }
        return out;
    }

    private List<String> phrase() {
        String phrase = word().replaceAll("[\\s\\h]+", " ").toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>(List.of(phrase));
        int space = phrase.indexOf(' ');
        if (space > 0 && inWord(phrase, space - 1)) {    // not "mr. jones"
            for (String first : Lemmatizer.candidates(phrase.substring(0, space))) {
                String base = first + phrase.substring(space);
                if (!out.contains(base)) out.add(base);
            }
        }
        return out;
    }

    /** Letters and digits with their combining marks; an apostrophe or a hyphen only between them. */
    private static boolean inWord(String s, int i) {
        if (i < 0 || i >= s.length()) return false;
        char c = s.charAt(i);
        if (letter(s, i)) return true;
        return (c == '\'' || c == '’' || c == '-') && i > 0 && i + 1 < s.length()
                && letter(s, i - 1) && letter(s, i + 1);
    }

    /** A mark belongs to the letter before it: the accent of a decomposed letter. */
    private static boolean letter(String s, int i) {
        while (i > 0 && Lemmatizer.isMark(s.charAt(i))) i--;
        return Character.isLetterOrDigit(s.charAt(i));
    }
}
