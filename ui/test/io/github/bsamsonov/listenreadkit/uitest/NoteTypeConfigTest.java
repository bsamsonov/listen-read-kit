package io.github.bsamsonov.listenreadkit.uitest;

import io.github.bsamsonov.listenreadkit.ui.WordCard;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class NoteTypeConfigTest {
    public static void main(String[] args) {
        WordCard.Config.Builder builder = WordCard.Config.builder().defaultDeck("deck").modelName("App (English)")
                .tags("tags").exportName("words.tsv").closeLabel(7);
        WordCard.Config usual = builder.build();
        eq("App (English)", usual.modelName("ru"));
        eq("App (English) (Ukrainian)", usual.modelName("uk"));

        WordCard.Config own = builder.modelNames(lang -> lang.equals("uk") ? "App (English-Ukrainian)" : null).build();
        eq("App (English-Ukrainian)", own.modelName("uk"));
        eq("App (English) (German)", own.modelName("de"));   // null: the usual name
        eq("App (English)", own.modelName("ru"));
        eq("App (English)", own.modelName());
        eq("App (English) (Ukrainian)", usual.modelName("uk"));
        System.out.println("NoteTypeConfigTest: OK");
    }
}
