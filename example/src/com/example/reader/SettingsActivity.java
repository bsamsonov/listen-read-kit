package com.example.reader;

import io.github.bsamsonov.listenreadkit.core.SettingsSections;
import io.github.bsamsonov.listenreadkit.ui.WordCard;

import android.content.Context;
import android.content.SharedPreferences;

/** The settings screen of the kit. The app keeps its own preferences apart from the file of the kit. */
public final class SettingsActivity extends io.github.bsamsonov.listenreadkit.ui.SettingsActivity {
    private static final String PREF_FONT = "font_sp";

    static float textSize(Context context) { return preferences(context).getFloat(PREF_FONT, 20); }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("reader", MODE_PRIVATE);
    }

    @Override protected SettingsSections sections() {
        return SettingsSections.of(SettingsSections.Section.APPEARANCE, SettingsSections.Section.TRANSLATOR,
                SettingsSections.Section.ANKI);
    }

    @Override protected float textSizeSp() { return textSize(this); }

    @Override protected void setTextSizeSp(float sp) { preferences(this).edit().putFloat(PREF_FONT, sp).apply(); }

    @Override protected WordCard.Config wordCardConfig() { return ReadingActivity.CARD; }
}
