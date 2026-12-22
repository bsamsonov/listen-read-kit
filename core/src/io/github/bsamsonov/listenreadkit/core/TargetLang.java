package io.github.bsamsonov.listenreadkit.core;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** What depends on the language of the translations. Russian keeps the names of the versions which had only it. */
public final class TargetLang {
    public static final String BUILT_IN = "ru", BUILT_IN_NAME = "\u0420\u0443\u0441\u0441\u043a\u0438\u0439";
    public static final String PREF = "dict_lang", PREF_DECK = "deck";

    private TargetLang() {}

    public static boolean isBuiltIn(String lang) { return BUILT_IN.equals(lang); }

    /** The first language of the phone with a dictionary, to offer before the user chooses; null if there is none. */
    public static String suggested(List<String> phone, Collection<String> downloadable) {
        for (String lang : phone) if (isBuiltIn(lang) || downloadable.contains(lang)) return lang;
        return null;
    }

    public static String deckKey(String lang) { return isBuiltIn(lang) ? PREF_DECK : PREF_DECK + "_" + lang; }

    public static boolean isDeckKey(String key) { return key.equals(PREF_DECK) || key.startsWith(PREF_DECK + "_"); }

    /** A separate deck, since studying a deck in Anki brings the cards of its subdecks too. */
    public static String defaultDeck(String base, String lang) {
        return isBuiltIn(lang) ? base : base + " (" + english(lang) + ")";
    }

    /** Reads a deck from a snapshot of the settings, which can be used for a whole Anki transfer. */
    public static String deck(Map<String, ?> settings, String base, String lang) {
        Object name = settings.get(deckKey(lang));
        return name == null ? defaultDeck(base, lang) : (String) name;
    }

    /** A note type of its own: Anki looks for duplicates within one. */
    public static String model(String base, String lang) {
        return defaultDeck(base, lang);
    }

    public static String[] templates(String lang) {
        String code = lang.toUpperCase(Locale.ROOT);
        return new String[]{"EN -> " + code, code + " -> EN"};
    }

    public static String english(String lang) { return Locale.forLanguageTag(lang).getDisplayLanguage(Locale.ENGLISH); }
}
