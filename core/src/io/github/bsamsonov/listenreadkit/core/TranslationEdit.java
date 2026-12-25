package io.github.bsamsonov.listenreadkit.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The text and write history of one open translation field. */
@Internal
public final class TranslationEdit {
    private final String word, initial;
    private String written;

    public TranslationEdit(String tapped, WordDict.Entry selected, List<WordDict.Sense> chosen,
            List<WordDict.Entry> dictionary, List<WordDict.Entry> own, List<WordParts.Part> parts) {
        word = word(tapped, selected, dictionary, own);
        List<String> texts = new ArrayList<>();
        if (selected != null && parts.stream().noneMatch(part -> part.entry() == selected)) {
            // The edit takes the place of the whole record: a sense which is not chosen must not disappear unseen
            WordDict.Entry record = CardTranslations.find(word, own);
            Set<WordDict.Sense> senses = new LinkedHashSet<>();
            for (WordDict.Sense sense : chosen) {
                if (record != null && record.senses.contains(sense)) senses.addAll(record.senses);
                else senses.add(sense);
            }
            for (WordDict.Sense sense : senses) texts.add(sense.translations);
        }
        initial = WordActions.ownTranslation(String.join("; ", texts));
    }

    private static String word(String tapped, WordDict.Entry selected, List<WordDict.Entry> dictionary,
            List<WordDict.Entry> own) {
        // Nothing is marked: a translation from scratch is about the only article, not about the tapped form of its word
        if (selected == null && dictionary.size() == 1 && !WordActions.line(dictionary.get(0).headword).contains(" ")) {
            selected = dictionary.get(0);
        }
        if (selected != null && own.contains(selected)) return selected.headword;
        if (selected != null && CardTranslations.find(selected.headword, dictionary) != null) {
            WordDict.Entry same = CardTranslations.find(selected.headword, own);
            if (same != null) return same.headword;
            // A record of an inflected form, "went", from before the edit of dictionary words: it is about the only article
            WordDict.Entry old = CardTranslations.find(tapped, own);
            if (old != null && dictionary.size() == 1 && !WordActions.line(selected.headword).contains(" ")) return old.headword;
            return selected.headword;
        }
        return WordActions.line(tapped);
    }

    public String word() { return word; }

    public String initial() { return initial; }

    public boolean isChanged(String typed) {
        return !WordActions.ownTranslation(typed).equals(written == null ? initial : written);
    }

    public String store(String typed) {
        String text = WordActions.ownTranslation(typed);
        if (text.isEmpty() || !isChanged(text)) return null;
        written = text;
        return written;
    }

    public String written() { return written; }

    public boolean corrects() { return !initial.isEmpty(); }

    public String copied(String typed) {
        String text = WordActions.ownTranslation(typed);
        return text.isEmpty() ? word : word + " — " + text;
    }
}
