package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.TextSize;

import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;

/** Android APIs newer than minSdk 29. */
final class Compat {
    private Compat() {}

    /** Dark icons on a light status and navigation bar. The window must have its content already. */
    static void lightBars(Window window, boolean light) {
        if (Build.VERSION.SDK_INT >= 30) {
            int bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            window.getInsetsController().setSystemBarsAppearance(light ? bars : 0, bars);
        } else {
            View decor = window.getDecorView();
            int bars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            int flags = decor.getSystemUiVisibility();
            decor.setSystemUiVisibility(light ? flags | bars : flags & ~bars);
        }
    }

    /** True if Android keeps a night mode for one app (12 and newer); below, {@link ThemedActivity} does it. */
    static boolean hasAppNightMode() { return Build.VERSION.SDK_INT >= 31; }

    /** Android exposes no getter for the saved app mode. An override can be inferred when it differs from a fixed system mode. */
    static Boolean inferAppNightMode(Context c) {
        if (!hasAppNightMode() || c.getSystemService(PowerManager.class).isPowerSaveMode()) return null;
        int system = c.getSystemService(UiModeManager.class).getNightMode();
        int app = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (system == UiModeManager.MODE_NIGHT_NO && app == Configuration.UI_MODE_NIGHT_YES) return true;
        if (system == UiModeManager.MODE_NIGHT_YES && app == Configuration.UI_MODE_NIGHT_NO) return false;
        return null;
    }

    static void setAppNightMode(Context c, Boolean night) {
        if (Build.VERSION.SDK_INT >= 31) {
            c.getSystemService(UiModeManager.class)
                    .setApplicationNightMode(night == null ? UiModeManager.MODE_NIGHT_AUTO
                            : night ? UiModeManager.MODE_NIGHT_YES : UiModeManager.MODE_NIGHT_NO);
        }
    }

    static float pixelsToSp(float pixels, DisplayMetrics metrics) {
        if (Build.VERSION.SDK_INT >= 34) return TypedValue.deriveDimension(TypedValue.COMPLEX_UNIT_SP, pixels, metrics);
        return TextSize.fromPixels(pixels, metrics.scaledDensity);
    }

    /** The address and arguments of a MediaStore query that must find unfinished files too. */
    @SuppressWarnings("deprecation")
    static Uri includingPending(Uri uri, Bundle query) {
        if (Build.VERSION.SDK_INT < 30) return MediaStore.setIncludePending(uri);
        query.putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE);
        return uri;
    }
}
