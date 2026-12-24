package io.github.bsamsonov.listenreadkit.uitest;

import io.github.bsamsonov.listenreadkit.ui.WordCard;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class MainButtonConfigTest {
    public static void main(String[] args) {
        WordCard.Config.Builder builder = WordCard.Config.builder().defaultDeck("deck").modelName("App (English)")
                .tags("tags").exportName("words.tsv").closeLabel(7);
        WordCard.Config usual = builder.build();
        eq(false, usual.saveIsMain());   // an app which does not ask keeps the filled close button
        eq(true, builder.saveIsMain(true).build().saveIsMain());
        eq(false, usual.saveIsMain());
        System.out.println("MainButtonConfigTest: OK");
    }
}
