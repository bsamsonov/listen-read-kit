package io.github.bsamsonov.listenreadkit.core;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class TargetLangTest {
    public static void main(String[] args) {
        // The names existing users have in Anki and in the settings.
        eq("ru", TargetLang.BUILT_IN);
        eq("Русский", TargetLang.BUILT_IN_NAME);
        eq("dict_lang", TargetLang.PREF);
        eq("deck", TargetLang.PREF_DECK);
        eq("deck", TargetLang.deckKey("ru"));
        eq("English::Books", TargetLang.defaultDeck("English::Books", "ru"));
        eq("Reader Companion (English)", TargetLang.model("Reader Companion (English)", "ru"));
        eq("[EN -> RU, RU -> EN]", Arrays.toString(TargetLang.templates("ru")));

        eq("deck_uk", TargetLang.deckKey("uk"));
        eq("English::Books (Ukrainian)", TargetLang.defaultDeck("English::Books", "uk"));
        eq("Reader Companion (English) (German)", TargetLang.model("Reader Companion (English)", "de"));
        eq("[EN -> UK, UK -> EN]", Arrays.toString(TargetLang.templates("uk")));
        eq(true, TargetLang.isDeckKey("deck_pl") && TargetLang.isDeckKey("deck") && !TargetLang.isDeckKey("dict_lang"));
        eq("Ukrainian", TargetLang.english("uk"));
        eq("Russian", TargetLang.english("ru"));
        eq(true, TargetLang.isBuiltIn("ru"));
        eq(false, TargetLang.isBuiltIn("uk"));
        Map<String, String> settings = new HashMap<>(Map.of("deck", "Books", "deck_de", "German words"));
        Map<String, String> snapshot = new HashMap<>(settings);
        settings.put("deck_de", "Changed during transfer");
        eq("Books", TargetLang.deck(snapshot, "Default", "ru"));
        eq("German words", TargetLang.deck(snapshot, "Default", "de"));
        eq("Default (French)", TargetLang.deck(snapshot, "Default", "fr"));
        eq("Default", TargetLang.deck(Map.of(), "Default", "ru"));

        List<String> files = List.of("uk", "de");
        eq("de", TargetLang.suggested(List.of("de"), files));
        eq("uk", TargetLang.suggested(List.of("en", "uk", "ru"), files));
        eq("ru", TargetLang.suggested(List.of("ru", "uk"), files));
        eq(null, TargetLang.suggested(List.of("en", "it"), files));
        eq(null, TargetLang.suggested(List.of(), files));
        System.out.println("TargetLangTest: OK");
    }
}
