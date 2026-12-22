package io.github.bsamsonov.listenreadkit.ui;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.TextView;

/** Optional activity-scoped settings controls. All calls are on the main thread. */
public interface TranslationSettings {
    /** Builds a row using the host settings screen's existing two-line row style. */
    interface RowFactory {
        View create(int title, TextView value, Runnable action);
    }

    /** Create the additional controls once, without a section heading. Return null for no controls. */
    View create(Activity activity, SharedPreferences settings, RowFactory rows);

    /** Called after creation, on resume and when the dictionary language changes. */
    void refresh(String lang);
}
