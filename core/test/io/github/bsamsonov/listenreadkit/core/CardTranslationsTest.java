package io.github.bsamsonov.listenreadkit.core;

import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class CardTranslationsTest {
    public static void main(String[] args) {
        WordDict.Entry go = WordDict.translated("go", "move");
        eq(List.of("went", "go"), CardTranslations.words("went", List.of(go)));
        eq(0, CardTranslations.place(go, "went", List.of(go)));

        WordDict.Entry leaf = WordDict.translated("leaf", "foliage");
        WordDict.Entry leave = WordDict.translated("leave", "depart");
        WordDict.Entry ownLeave = WordDict.translated("Leave", "go away");
        WordDict.Entry ownLeaves = WordDict.translated("LEAVES", "foliage or departures");
        List<WordDict.Entry> dictionary = List.of(leaf, leave, ownLeaves);
        eq(List.of("leaves", "leaf", "leave"), CardTranslations.words("leaves", dictionary));
        eq(1, CardTranslations.place(ownLeave, "leaves", dictionary));
        eq(0, CardTranslations.place(ownLeaves, "leaves", dictionary));
        eq(0, CardTranslations.place(go, "leaves", dictionary));
        eq(leaf, CardTranslations.first("leaves", dictionary, List.of(ownLeave)));
        List<WordDict.Entry> ordered = CardTranslations.ordered("leaves", dictionary, List.of(ownLeave, ownLeaves));
        eq(List.of(ownLeaves, ownLeave), ordered);
        eq(ownLeaves, CardTranslations.first("leaves", dictionary, ordered));

        WordDict.Entry dont = WordDict.translated("don't", "do not");
        eq(List.of("Don’t", "go"), CardTranslations.words("Don’t", List.of(go, dont)));
        eq(dont, CardTranslations.find("DON’T", List.of(dont)));
        eq(0, CardTranslations.place(dont, "Don’t", List.of(go, dont)));
        System.out.println("CardTranslationsTest: OK");
    }
}
