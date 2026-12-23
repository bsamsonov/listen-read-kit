package docs.core;

import io.github.bsamsonov.listenreadkit.core.AnkiResult;
import io.github.bsamsonov.listenreadkit.core.Card;
import io.github.bsamsonov.listenreadkit.core.SettingsSections;
import io.github.bsamsonov.listenreadkit.core.TargetLang;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Cards {
    static String report(AnkiResult result) {
        return switch (result) {
            case ADDED -> "Added";
            case DUPLICATE -> "Already in Anki";
            case NO_ANKIDROID -> "AnkiDroid is not installed";
            case NO_PERMISSION -> "No access to AnkiDroid";
            case FAILED -> "AnkiDroid did not take the card";
            case NOTE_TYPE_CHANGED -> "The note type was changed in AnkiDroid";
        };
    }

    public static void main(String[] args) {
        Card card = new Card("give up", "", "aufgeben", "She gave up.", "Book, chapter 1", "de");
        Map<String, ?> settings = Map.of();                        // on Android: preferences.getAll()
        String deck = TargetLang.deck(settings, "Reading", card.lang);   // "Reading (German)"
        String model = TargetLang.model("My notes", card.lang);          // "My notes (German)"

        check(deck.equals("Reading (German)") && model.equals("My notes (German)"));
        check(TargetLang.deck(Map.of("deck_de", "Mine"), "Reading", "de").equals("Mine"));
        check(TargetLang.defaultDeck("Reading", "ru").equals("Reading"));
        check(TargetLang.deckKey("ru").equals(TargetLang.PREF_DECK) && TargetLang.deckKey("de").equals("deck_de"));
        check(TargetLang.isDeckKey("deck_de") && !TargetLang.isDeckKey(TargetLang.PREF));
        check(TargetLang.isBuiltIn(TargetLang.BUILT_IN) && !TargetLang.isBuiltIn(null));
        check(!TargetLang.BUILT_IN_NAME.isEmpty());
        check(TargetLang.english("uk").equals("Ukrainian"));
        check(List.of(TargetLang.templates("de")).equals(List.of("EN -> DE", "DE -> EN")));
        check("de".equals(TargetLang.suggested(List.of("it", "de", "ru"), Set.of("de", "fr"))));
        check(TargetLang.suggested(List.of("it"), Set.of("de")) == null);

        Card russian = new Card("cat", "", "", "", "");
        check(russian.lang.equals("ru") && russian.word.equals("cat") && russian.ipa.isEmpty());
        check(russian.translation.isEmpty() && russian.example.isEmpty() && russian.source.isEmpty());
        try {
            new Card("cat", "", "", "", "", "de-DE");
            throw new AssertionError("accepted");
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage() != null);
        }
        check(report(AnkiResult.ADDED).equals("Added"));

        SettingsSections sections = SettingsSections.of(SettingsSections.Section.ANKI,
                SettingsSections.Section.APPEARANCE, SettingsSections.Section.ANKI);
        check(sections.visible().equals(List.of(SettingsSections.Section.APPEARANCE, SettingsSections.Section.ANKI)));
        check(SettingsSections.of().visible().isEmpty());
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
