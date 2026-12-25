package io.github.bsamsonov.listenreadkit.core;

import java.util.ArrayList;
import java.util.List;

/** The words and positions of the reader's translations on a card. */
@Internal
public final class CardTranslations {
    private CardTranslations() {}

    public static List<String> words(String tapped, List<WordDict.Entry> dictionary) {
        List<String> words = new ArrayList<>(List.of(tapped));
        for (WordDict.Entry entry : dictionary) {
            if (words.stream().noneMatch(word -> sameWord(word, entry.headword))) words.add(entry.headword);
        }
        return words;
    }

    /** Zero means the top of the card; any other index is the dictionary entry it goes above. */
    public static int place(WordDict.Entry own, String tapped, List<WordDict.Entry> dictionary) {
        if (!sameWord(own.headword, tapped)) {
            for (int i = 0; i < dictionary.size(); i++) {
                if (sameWord(own.headword, dictionary.get(i).headword)) return i;
            }
        }
        return 0;
    }

    public static WordDict.Entry find(String word, List<WordDict.Entry> entries) {
        for (WordDict.Entry entry : entries) if (sameWord(word, entry.headword)) return entry;
        return null;
    }

    public static List<WordDict.Entry> ordered(String tapped, List<WordDict.Entry> dictionary, List<WordDict.Entry> own) {
        List<WordDict.Entry> ordered = new ArrayList<>();
        for (String word : words(tapped, dictionary)) {
            WordDict.Entry entry = find(word, own);
            if (entry != null) ordered.add(entry);
        }
        return ordered;
    }

    public static WordDict.Entry first(String tapped, List<WordDict.Entry> dictionary, List<WordDict.Entry> orderedOwn) {
        for (WordDict.Entry own : orderedOwn) if (place(own, tapped, dictionary) == 0) return own;
        return dictionary.isEmpty() ? null : dictionary.get(0);
    }

    private static boolean sameWord(String a, String b) {
        return WordActions.key(a).equalsIgnoreCase(WordActions.key(b));
    }
}
