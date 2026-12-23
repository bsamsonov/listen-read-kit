package io.github.bsamsonov.listenreadkit.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;

/** Per-app appearance, following the system until the reader chooses Day or Night. */
public class ThemedActivity extends Activity {
    private static final String PREF_NIGHT = "night";
    private static boolean restored;
    private Boolean appliedNight;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        appliedNight = chosenNight(base);
        if (appliedNight == null) return;
        Configuration over = new Configuration();
        over.fontScale = 0;
        over.uiMode = appliedNight ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        applyOverrideConfiguration(over);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (!Compat.hasAppNightMode()) return;
        Boolean night = toRestore(settings(this));
        if (night != null) Compat.setAppNightMode(this, night);
    }

    /**
     * The choice to give to the system again, which does not move with a backup to a new phone. Once per process, so
     * that the screen built anew cannot start over; null if the reader has made no choice.
     */
    static Boolean toRestore(SharedPreferences p) {
        if (restored) return null;
        restored = true;
        return p.contains(PREF_NIGHT) ? Boolean.valueOf(p.getBoolean(PREF_NIGHT, false)) : null;
    }

    private static SharedPreferences settings(Context c) {
        return c.getSharedPreferences(WordCard.PREFS, MODE_PRIVATE);
    }

    protected static Boolean themeChoice(Context c) {
        SharedPreferences p = settings(c);
        return p.contains(PREF_NIGHT) ? Boolean.valueOf(p.getBoolean(PREF_NIGHT, false)) : Compat.inferAppNightMode(c);
    }

    /** The choice the activity needs to apply itself on Android 10 and 11. */
    protected static Boolean chosenNight(Context c) {
        return Compat.hasAppNightMode() ? null : themeChoice(c);
    }

    protected boolean themeOverrideChanged() {
        return !java.util.Objects.equals(appliedNight, chosenNight(this));
    }

    public static boolean isNight(Configuration c) {
        return (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    protected void chooseTheme(Boolean night) {
        SharedPreferences.Editor editor = settings(this).edit();
        if (night == null) editor.remove(PREF_NIGHT);
        else editor.putBoolean(PREF_NIGHT, night);
        editor.apply();
        if (Compat.hasAppNightMode()) Compat.setAppNightMode(this, night);
        else if (themeOverrideChanged()) recreate();
    }
}
