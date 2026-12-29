package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.Card;
import io.github.bsamsonov.listenreadkit.core.SenseHint;
import io.github.bsamsonov.listenreadkit.core.TargetLang;
import io.github.bsamsonov.listenreadkit.core.TranslationEdit;
import io.github.bsamsonov.listenreadkit.core.WordActions;
import io.github.bsamsonov.listenreadkit.core.WordDict;
import io.github.bsamsonov.listenreadkit.core.WordParts;
import io.github.bsamsonov.listenreadkit.core.Words;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Chosen senses and the headword they belong to. */
final class CardChoice {
    private final List<WordDict.Sense> chosen = new ArrayList<>();
    private WordDict.Entry entry;
    /** The reader has tapped a sense of this card. */
    private boolean manuallyChosen;
    /** The rows are parts or doubtful translations: a word can be saved without any of them. */
    private boolean showsParts;

    void reset() {
        chosen.clear();
        entry = null;
        manuallyChosen = false;
        showsParts = false;
    }

    void showParts(boolean shown) { showsParts = shown; }

    boolean canEditRows(boolean hasRows) { return hasRows || showsParts; }

    void tap(WordDict.Entry e, WordDict.Sense s) {
        manuallyChosen = true;
        toggle(e, s);
    }

    /** Senses of one headword can be combined; one of another headword starts over. */
    void toggle(WordDict.Entry e, WordDict.Sense s) {
        if (entry == null || !entry.headword.equals(e.headword)) chosen.clear();
        entry = e;
        if (!chosen.remove(s)) chosen.add(s);
        if (showsParts && chosen.isEmpty()) entry = null;   // the next choice starts from the word itself
    }

    boolean forget(WordDict.Entry former) {
        boolean chosenBefore = false;
        for (WordDict.Sense s : former.senses) chosenBefore |= chosen.remove(s);
        return chosenBefore;
    }

    /** Chooses the sense used in the translation of the sentence, unless the reader has already made the choice. */
    WordDict.Sense chooseHint(Words w, String lang, boolean blocked, List<WordDict.Entry> dictionary, String translation) {
        if (!TargetLang.isBuiltIn(lang) || w.isPhrase() || blocked || manuallyChosen) return null;
        WordDict.Sense hint = SenseHint.find(dictionary, translation);
        if (hint == null) return null;
        for (WordDict.Entry e : dictionary) {
            if (!e.senses.contains(hint)) continue;
            chosen.clear();
            toggle(e, hint);
            return hint;
        }
        return null;
    }

    boolean keepsHint(WordDict.Sense hint) { return !manuallyChosen && includes(hint); }

    boolean includes(WordDict.Sense sense) { return chosen.contains(sense); }

    boolean isEmpty() { return chosen.isEmpty(); }

    boolean isCorrection(Set<WordDict.Sense> corrected) { return chosen.size() == 1 && corrected.contains(chosen.get(0)); }

    TranslationEdit edit(String word, List<WordDict.Entry> dictionary, List<WordDict.Entry> own, List<WordParts.Part> parts) {
        return new TranslationEdit(word, chosen.isEmpty() ? null : entry, chosen, dictionary, own, parts);
    }

    Card card(String tapped, String sentence, String source, String lang) {
        List<String> translations = new ArrayList<>();
        for (WordDict.Sense s : chosen) translations.add(s.translations);
        return new Card(entry == null ? WordActions.line(tapped) : entry.headword, "", String.join("; ", translations), sentence, source, lang);
    }
}
