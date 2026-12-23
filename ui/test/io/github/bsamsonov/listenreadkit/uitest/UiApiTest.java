package io.github.bsamsonov.listenreadkit.uitest;

import io.github.bsamsonov.listenreadkit.ui.TranslationSource;
import io.github.bsamsonov.listenreadkit.ui.WordCard;

import java.util.function.Consumer;

/** The configuration of the card and the smallest translation source a host can write. */
final class UiApiTest {
    public static void main(String[] args) {
        WordCard.Config config = builder("deck", "model", "tags", "words.tsv", 7).build();
        String seen = config.defaultDeck() + "|" + config.modelName() + "|" + config.tags() + "|" + config.exportName()
                + "|" + config.closeLabel();
        check(seen.equals("deck|model|tags|words.tsv|7"), seen);
        missing(builder(null, "model", "tags", "words.tsv", 7), "defaultDeck");
        missing(builder("deck", null, "tags", "words.tsv", 7), "modelName");
        missing(builder("deck", "model", null, "words.tsv", 7), "tags");
        missing(builder("deck", "model", "tags", null, 7), "exportName");
        missing(builder("deck", "model", "tags", "words.tsv", 0), "closeLabel");

        TranslationSource source = new TranslationSource() {
            @Override public Lookup lookup(Request request, Consumer<Result> done) { return null; }
            @Override public boolean translate(Request request, Runnable openExternal, Consumer<Result> supplement,
                                               Consumer<String> sentenceHint) { return false; }
        };
        source.onStart();
        source.onStop();
        source.close();
        source.destroy();
        System.out.println("UiApiTest: ok");
    }

    private static WordCard.Config.Builder builder(String deck, String model, String tags, String export, int close) {
        WordCard.Config.Builder b = WordCard.Config.builder().closeLabel(close);
        if (deck != null) b.defaultDeck(deck);
        if (model != null) b.modelName(model);
        if (tags != null) b.tags(tags);
        if (export != null) b.exportName(export);
        return b;
    }

    private static void missing(WordCard.Config.Builder builder, String name) {
        try {
            builder.build();
        } catch (IllegalStateException e) {
            check(e.getMessage().contains(name), e.getMessage());
            return;
        }
        throw new AssertionError("built without " + name);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
