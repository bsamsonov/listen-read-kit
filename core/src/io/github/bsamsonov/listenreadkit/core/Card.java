package io.github.bsamsonov.listenreadkit.core;

/** One vocabulary card. Plain text, no HTML. */
public final class Card {
    public final String word, ipa, translation, example, source, lang;

    public Card(String word, String ipa, String translation, String example, String source) {
        this(word, ipa, translation, example, source, TargetLang.BUILT_IN);
    }

    public Card(String word, String ipa, String translation, String example, String source, String lang) {
        DictInfo.checkLang(lang);
        this.word = word;
        this.ipa = ipa;
        this.translation = translation;
        this.example = example;
        this.source = source;
        this.lang = lang;
    }
}
