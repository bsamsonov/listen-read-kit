package docs.ui;

import io.github.bsamsonov.listenreadkit.ui.R;
import io.github.bsamsonov.listenreadkit.ui.ThemedActivity;
import io.github.bsamsonov.listenreadkit.ui.TranslationLanguage;
import io.github.bsamsonov.listenreadkit.ui.Ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;

/** A screen of the app with the look of the kit; it offers the dictionary of the language of the phone once. */
public final class LibraryActivity extends ThemedActivity {
    private Button language;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(getColor(R.color.kit_background));
        root.addView(Ui.header(this, android.R.string.untitled, this::finish),
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        language = Ui.bigButton(this, false);
        language.setOnClickListener(v -> startActivity(TranslationLanguage.screen(this)));
        root.addView(language, ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, Ui.BIG));
        setContentView(root);
        Ui.systemBars(getWindow());
        offerLanguage();
    }

    private void offerLanguage() {
        String name = TranslationLanguage.offer(this);
        if (name == null || getPreferences(MODE_PRIVATE).getBoolean("offered", false)) return;
        getPreferences(MODE_PRIVATE).edit().putBoolean("offered", true).apply();
        new AlertDialog.Builder(this)
                .setMessage("Download the dictionary for " + name + "?")
                .setPositiveButton(android.R.string.ok, (d, w) -> startActivity(TranslationLanguage.screen(this)))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override protected void onResume() {
        super.onResume();
        if (themeOverrideChanged()) recreate();
        language.setVisibility(TranslationLanguage.canChoose(this) ? Button.VISIBLE : Button.GONE);
        language.setText(TranslationLanguage.name(this));
    }
}
