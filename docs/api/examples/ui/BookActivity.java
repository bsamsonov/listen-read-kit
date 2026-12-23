package docs.ui;

import io.github.bsamsonov.listenreadkit.core.Words;
import io.github.bsamsonov.listenreadkit.ui.ThemedActivity;
import io.github.bsamsonov.listenreadkit.ui.WordCard;

import android.os.Bundle;
import android.widget.LinearLayout;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** A card with a translation source. */
public final class BookActivity extends ThemedActivity {
    private GlossarySource source;
    private WordCard card;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        source = new GlossarySource((text, sentence, lang) -> null);
        card = new WordCard(this, () -> {}, HostSettings.CARD, source);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setFitsSystemWindows(true);
        column.addView(card, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        column.addView(card.buttons, MATCH_PARENT, WRAP_CONTENT);
        setContentView(column);
        WordCard.prepare(getApplicationContext());
    }

    /** The offsets are indexes of the Java string (UTF-16), the end is exclusive. */
    void openSelection(String text, int start, int end) {
        card.open(Words.range(text, start, end), "Chapter 1");
    }

    @Override protected void onResume() {
        super.onResume();
        if (themeOverrideChanged()) recreate();
    }

    @Override protected void onStart() {
        super.onStart();
        card.onStart();
    }

    @Override protected void onStop() {
        card.onStop();
        super.onStop();
    }

    @Override protected void onDestroy() {
        card.onDestroy();
        source.shutdown();
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(requestCode, permissions, grants);
        card.onRequestPermissionsResult(requestCode);
    }

    @Override public void onBackPressed() {
        if (card.isOpen()) card.close();
        else super.onBackPressed();
    }
}
