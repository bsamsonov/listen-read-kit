package io.github.bsamsonov.listenreadkit.core;

import java.util.regex.Pattern;

/**
 * The short translation the reader has copied in ChatGPT for the open card. Android does not tell which app a text on the
 * clipboard comes from, so only a text that can be nothing else is taken, and the reader can undo it.
 */
@Internal
public final class CopiedTranslation {
    private static final int LONGEST = 80;
    private static final Pattern LINE_BREAK = Pattern.compile("\\R");
    private static final Pattern ADDRESS = Pattern.compile("://|@|^www\\.", Pattern.CASE_INSENSITIVE);

    private CopiedTranslation() {}

    /** What the clipboard tells before its text is read; the times are in milliseconds, {@code asked} is 0 if ChatGPT was not asked. */
    public static boolean mayBe(long asked, long copied, boolean isText, boolean sensitive) {
        return asked != 0 && copied > asked && isText && !sensitive;
    }

    /** One line for the translation field; empty if the text is something else. */
    public static String of(CharSequence copied, String word, String sentence) {
        if (copied == null) return "";
        String stripped = Whitespace.strip(copied.toString());   // the button of ChatGPT adds a line break at the end
        String text = WordActions.ownTranslation(stripped);
        boolean fits = !LINE_BREAK.matcher(stripped).find() && text.length() <= LONGEST
                && text.codePoints().anyMatch(Character::isLetter) && !ADDRESS.matcher(text).find()
                && !text.equals(WordActions.line(word)) && !text.equals(WordActions.line(sentence));
        return fits ? text : "";
    }
}
