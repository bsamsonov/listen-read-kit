package io.github.bsamsonov.listenreadkit.core;

/** The button that sends the word on the card to AnkiDroid: whether it is there and whether it can be tapped. */
@Internal
public final class AnkiButton {
    private boolean available, sent;

    /** AnkiDroid may be installed or removed while the card is open. */
    public void available(boolean yes) { available = yes; }

    /** Without AnkiDroid there is nowhere to save a word. */
    public boolean visible() { return available; }

    /** Another word or another choice of translations: it can be sent. */
    public void changed() { sent = false; }

    public void sent() { sent = true; }

    /** The choice on the card is the one that was sent, and AnkiDroid has not refused it. */
    public boolean isSent() { return sent; }

    /** The word is not in AnkiDroid. */
    public static boolean refused(AnkiResult result) { return result != AnkiResult.ADDED && result != AnkiResult.DUPLICATE; }

    /** A refused word is kept nowhere else, so the reader can send it again. */
    public void answered(AnkiResult result) {
        if (refused(result)) sent = false;
    }

    /** For a message without the card. Android shows two lines of it, so a long phrase must leave room for the reason. */
    public static String refusal(String word, String reason) {
        return (word.length() > 30 ? word.substring(0, 29) + "…" : word) + ": " + reason;
    }

    /**
     * {@code chosen}: a translation is chosen on the card. {@code edited}: the text in the field for an own translation
     * differs from the card, and {@code own} is that text: it is what would be sent.
     */
    public boolean enabled(boolean chosen, boolean edited, String own) {
        return available && (edited ? !own.isEmpty() : chosen && !sent);
    }
}
