package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.anki.AnkiDroid;
import io.github.bsamsonov.listenreadkit.core.DictInfo;
import io.github.bsamsonov.listenreadkit.core.SettingsSections;
import io.github.bsamsonov.listenreadkit.core.TargetLang;
import io.github.bsamsonov.listenreadkit.core.TextSize;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;


import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Shared settings screen. The host supplies the sections, text size and Anki configuration. */
public abstract class SettingsActivity extends ThemedActivity {
    private static final String ANKIDROID = "com.ichi2.anki";

    private SharedPreferences settings;
    private TextView deckValue;
    private View deckRow, installRow;
    private TextView languageValue;
    private TranslationSettings translationControls;

    protected abstract SettingsSections sections();
    protected abstract float textSizeSp();
    protected abstract void setTextSizeSp(float sp);
    protected abstract WordCard.Config wordCardConfig();

    /** Hosts with a custom section can add their own heading and rows here. */
    protected void addCustomSection(LinearLayout content) {}

    /** Hosts can add rows after all sections, for example a screen about the app. */
    protected void addFooter(LinearLayout content) {}

    /** Hosts may supply additional translation controls for the Translation section. */
    protected TranslationSettings translationSettings() { return null; }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        settings = getSharedPreferences(WordCard.PREFS, MODE_PRIVATE);
        int pad = Ui.dp(this, 16);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, 0, pad, pad);
        for (SettingsSections.Section section : sections().visible()) {
            switch (section) {
                case APPEARANCE -> addAppearance(content);
                case CUSTOM -> addCustomSection(content);
                case TRANSLATOR -> addTranslation(content);
                case ANKI -> addAnki(content);
            }
        }
        addFooter(content);

        ScrollView scroll = new ScrollView(this);
        Ui.scrollbar(scroll, getColor(R.color.kit_text));
        scroll.addView(content);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(Ui.header(this, R.string.kit_settings, this::finish), MATCH_PARENT, WRAP_CONTENT);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(getColor(R.color.kit_background));
        setContentView(root);
        Ui.systemBars(getWindow());
    }

    private TextView label(int text, int size, int color) {
        TextView t = new TextView(this);
        if (text != 0) t.setText(text);
        t.setTextSize(size);
        t.setTextColor(getColor(color));
        return t;
    }

    protected void sectionHeading(LinearLayout content, int title) {
        TextView heading = label(title, 20, R.color.kit_accent);
        heading.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 4));
        heading.setAccessibilityHeading(true);
        content.addView(heading);
    }

    /** A two-line setting, with a value supplied by the host or updated when the setting changes. */
    protected LinearLayout settingRow(int title, TextView value, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 64));
        row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        row.addView(label(title, 18, R.color.kit_text));
        row.addView(value);
        android.util.TypedValue ripple = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        row.setBackgroundResource(ripple.resourceId);
        row.setOnClickListener(v -> action.run());
        row.setFocusable(true);
        return row;
    }

    private void addAppearance(LinearLayout content) {
        sectionHeading(content, R.string.kit_settings_appearance);
        TextView themeValue = label(themeLabel(), 16, R.color.kit_muted);
        content.addView(settingRow(R.string.kit_settings_theme, themeValue, () -> chooseThemeDialog(themeValue)));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 64));
        LinearLayout sizeLabels = new LinearLayout(this);
        sizeLabels.setOrientation(LinearLayout.VERTICAL);
        sizeLabels.addView(label(R.string.kit_font_size, 18, R.color.kit_text));
        TextView sizeValue = label(0, 16, R.color.kit_muted);
        sizeLabels.addView(sizeValue);
        row.addView(sizeLabels, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView sample = label(R.string.kit_font_sample, 18, R.color.kit_text);
        Button minus = Ui.bigButton(this, false);
        minus.setText("−");
        minus.setContentDescription(getString(R.string.kit_font_smaller));
        Button plus = Ui.bigButton(this, false);
        plus.setText("+");
        plus.setContentDescription(getString(R.string.kit_font_larger));
        LinearLayout.LayoutParams minusParams = new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56));
        minusParams.setMarginEnd(Ui.dp(this, 8));
        row.addView(minus, minusParams);
        row.addView(plus, Ui.dp(this, 56), Ui.dp(this, 56));
        Runnable refresh = () -> {
            float size = textSizeSp();
            sizeValue.setText(getString(R.string.kit_font_size_value, size));
            sample.setTextSize(size);
            minus.setEnabled(TextSize.smaller(size) != size);
            plus.setEnabled(TextSize.larger(size) != size);
        };
        minus.setOnClickListener(v -> {
            setTextSizeSp(TextSize.smaller(textSizeSp()));
            refresh.run();
        });
        plus.setOnClickListener(v -> {
            setTextSizeSp(TextSize.larger(textSizeSp()));
            refresh.run();
        });
        content.addView(row);
        sample.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        content.addView(sample);
        refresh.run();
    }

    private int themeLabel() {
        Boolean choice = themeChoice(this);
        return choice == null ? R.string.kit_theme_system : choice ? R.string.kit_theme_night : R.string.kit_theme_day;
    }

    private void chooseThemeDialog(TextView value) {
        int[] labels = {R.string.kit_theme_system, R.string.kit_theme_day, R.string.kit_theme_night};
        CharSequence[] options = {getText(labels[0]), getText(labels[1]), getText(labels[2])};
        Boolean choice = themeChoice(this);
        int checked = choice == null ? 0 : choice ? 2 : 1;
        new AlertDialog.Builder(this).setTitle(R.string.kit_settings_theme)
                .setSingleChoiceItems(options, checked, (dialog, which) -> {
                    dialog.dismiss();
                    chooseTheme(which == 0 ? null : which == 2);
                    value.setText(labels[which]);
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    // ---------------------------------------------------------------- translation

    private void addTranslation(LinearLayout content) {
        boolean catalog = Dicts.available(this);
        translationControls = translationSettings();
        View controls = translationControls == null ? null : translationControls.create(this, settings, this::settingRow);
        if (controls == null) translationControls = null;
        if (!catalog && controls == null) return;
        sectionHeading(content, R.string.kit_settings_translation);
        if (catalog) {
            languageValue = label(0, 16, R.color.kit_muted);
            content.addView(settingRow(R.string.kit_settings_language, languageValue,
                    () -> startActivity(new Intent(this, LanguageActivity.class))));
        }
        if (controls != null) content.addView(controls, MATCH_PARENT, WRAP_CONTENT);
    }

    // ---------------------------------------------------------------- Anki

    private void addAnki(LinearLayout content) {
        sectionHeading(content, R.string.kit_settings_anki);
        deckValue = label(0, 16, R.color.kit_muted);
        deckRow = settingRow(R.string.kit_settings_deck, deckValue, this::chooseDeck);
        content.addView(deckRow);
        TextView install = label(R.string.kit_settings_install_anki_about, 16, R.color.kit_muted);
        installRow = settingRow(R.string.kit_settings_install_anki, install, this::installAnki);
        content.addView(installRow);
    }

    private void installAnki() {
        for (String page : new String[]{"market://details?id=", "https://play.google.com/store/apps/details?id="}) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(page + ANKIDROID)));
                return;
            } catch (ActivityNotFoundException e) {
                // no app store: its page in a browser
            }
        }
    }

    private String deck(String lang) {
        return settings.getString(TargetLang.deckKey(lang), TargetLang.defaultDeck(wordCardConfig().defaultDeck(), lang));
    }

    private void chooseDeck() {
        String lang = Dicts.current(this);
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(deck(lang));
        input.setSelectAllOnFocus(true);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
        box.addView(input, MATCH_PARENT, WRAP_CONTENT);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.kit_settings_deck).setView(box)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isBlank()) {
                input.setError(getString(R.string.kit_settings_deck_required));
                return;
            }
            settings.edit().putString(TargetLang.deckKey(lang), name).apply();
            deckValue.setText(deck(Dicts.current(this)));
            dialog.dismiss();
        }));
        input.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
    }

    private void updateLanguage() {
        DictInfo info = Dicts.currentInfo(this);
        String lang = info == null ? TargetLang.BUILT_IN : info.lang();
        if (languageValue != null) languageValue.setText(info == null ? TargetLang.BUILT_IN_NAME : info.name());
        if (translationControls != null) translationControls.refresh(lang);
        if (deckValue != null) deckValue.setText(deck(lang));
    }

    @Override protected void onResume() {
        super.onResume();
        if (Dicts.available(this)) Dicts.listen(this::updateLanguage);
        updateLanguage();   // the dictionary or translation controls may have changed meanwhile
        if (deckRow == null) return;
        boolean available = AnkiDroid.isAvailable(this);   // it may have been installed meanwhile
        deckRow.setVisibility(available ? View.VISIBLE : View.GONE);
        installRow.setVisibility(available ? View.GONE : View.VISIBLE);
    }

    @Override protected void onPause() {
        super.onPause();
        if (Dicts.available(this)) Dicts.listen(null);
    }
}
