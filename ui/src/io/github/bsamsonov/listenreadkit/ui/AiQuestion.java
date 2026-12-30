package io.github.bsamsonov.listenreadkit.ui;

import java.util.function.Predicate;

/** A question the reader has taken from the card to ChatGPT; see {@link WordCard#setOnAiQuestion}. */
public final class AiQuestion {
    private final String word, sentence;
    private final Predicate<String> card;

    AiQuestion(String word, String sentence, Predicate<String> card) {
        this.word = word;
        this.sentence = sentence;
        this.card = card;
    }

    /** The tapped word or phrase. */
    public String word() { return word; }

    public String sentence() { return sentence; }

    /**
     * Gives the card a translation as if the reader had typed it. If the word has an own translation already, the field is opened
     * with the new text, and Done or Cancel decides. Returns false, and changes nothing, if the card is closed, shows another
     * word or language, still waits for the dictionary, or its translation is being edited. Main thread only.
     */
    public boolean answer(String translation) { return card.test(translation); }
}
