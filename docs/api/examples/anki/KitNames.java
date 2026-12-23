package docs.anki;

import android.content.Context;
import android.content.SharedPreferences;

import io.github.bsamsonov.listenreadkit.anki.AnkiDroid;
import io.github.bsamsonov.listenreadkit.core.Card;
import io.github.bsamsonov.listenreadkit.core.TargetLang;
import io.github.bsamsonov.listenreadkit.ui.WordCard;

/** An {@link AnkiDroid} that writes to the same decks and note types as the word card of the kit. */
public final class KitNames {
    private KitNames() {}

    public static AnkiDroid forCard(Context context, WordCard.Config config, Card card) {
        SharedPreferences settings = context.getSharedPreferences(WordCard.PREFS, Context.MODE_PRIVATE);
        String deck = TargetLang.deck(settings.getAll(), config.defaultDeck(), card.lang);
        String noteType = TargetLang.model(config.modelName(), card.lang);
        return new AnkiDroid(context, deck, noteType, config.tags(), card.lang);
    }
}
