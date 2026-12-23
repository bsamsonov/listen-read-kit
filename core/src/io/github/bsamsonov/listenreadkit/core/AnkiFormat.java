package io.github.bsamsonov.listenreadkit.core;

import java.util.Arrays;
import java.util.List;

public final class AnkiFormat {
    public static final String SEPARATOR = "\u001f";

    /** The fields of the note type as the kit creates it, in the form of the provider. */
    public static final String FIELD_NAMES = String.join(SEPARATOR, "Word", "IPA", "Translation", "Example", "Source");

    /** What to do with the two card templates of an existing note type. */
    public enum Templates { READY, REWRITE, CHANGED }

    private AnkiFormat() {}

    public static String fields(Card card) {
        return fields(card, FIELD_NAMES);
    }

    /**
     * The values of a note in the order of the fields of its type, which may have more than ours: those stay empty.
     * Null if one of ours is missing.
     */
    public static String fields(Card card, String typeFields) {
        List<String> ours = names(FIELD_NAMES);
        String[] values = {card.word, card.ipa, card.translation, card.example, card.source};
        List<String> names = names(typeFields);
        if (!names.containsAll(ours)) return null;
        String[] out = new String[names.size()];
        Arrays.fill(out, "");
        for (int i = 0; i < values.length; i++) out[names.indexOf(ours.get(i))] = escape(values[i]);
        return String.join(SEPARATOR, out);
    }

    /** The place of the field Word among the fields of a note type; -1 if there is none. */
    public static int wordField(String typeFields) {
        return names(typeFields).indexOf("Word");
    }

    private static List<String> names(String typeFields) {
        return Arrays.asList(typeFields.split(SEPARATOR, -1));
    }

    /**
     * Our templates are looked for by name, others do not matter. A type without notes and with as many templates
     * as the kit makes is what a failed creation leaves: they are written again.
     */
    public static Templates templates(List<String> existing, String[] ours, boolean hasNotes) {
        if (existing.containsAll(Arrays.asList(ours))) return Templates.READY;
        return !hasNotes && existing.size() == ours.length ? Templates.REWRITE : Templates.CHANGED;
    }

    public static boolean sameWord(String fields, String word) {
        return sameWord(fields, 0, word);
    }

    public static boolean sameWord(String fields, int index, String word) {
        List<String> values = names(fields);
        if (index >= values.size()) return false;
        return values.get(index).replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#x27;", "'").replace("&#39;", "'")
                .replace("&apos;", "'").replace("&#31;", SEPARATOR).replace("&amp;", "&")
                .equalsIgnoreCase(word);
    }

    private static String escape(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#x27;").replace(SEPARATOR, "&#31;");
    }
}
