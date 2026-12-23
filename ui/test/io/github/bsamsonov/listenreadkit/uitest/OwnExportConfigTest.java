package io.github.bsamsonov.listenreadkit.uitest;

import io.github.bsamsonov.listenreadkit.ui.WordCard;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class OwnExportConfigTest {
    public static void main(String[] args) {
        WordCard.Config.Builder builder = WordCard.Config.builder().defaultDeck("deck").modelName("model")
                .tags("tags").exportName("words.tsv").closeLabel(7);
        eq(null, builder.build().ownExportName());
        WordCard.Config config = builder.ownExportName("own.tsv").build();
        eq("own.tsv", config.ownExportName());
        eq("words.tsv", config.exportName());
        eq(null, builder.ownExportName(null).build().ownExportName());
        eq("own.tsv", config.ownExportName());
        System.out.println("OwnExportConfigTest: OK");
    }
}
