package docs.ui;

import io.github.bsamsonov.listenreadkit.core.SettingsSections;
import io.github.bsamsonov.listenreadkit.ui.R;
import io.github.bsamsonov.listenreadkit.ui.SettingsActivity;
import io.github.bsamsonov.listenreadkit.ui.TranslationSettings;
import io.github.bsamsonov.listenreadkit.ui.WordCard;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The settings screen with a section of the app, a control of its translation source and a footer. */
public final class HostSettings extends SettingsActivity {
    static final WordCard.Config CARD = WordCard.Config.builder()
            .defaultDeck("English::Books")
            .modelName("English Books")
            .tags("english books")
            .exportName("book_words.tsv")
            .closeLabel(android.R.string.ok)
            .build();

    private SharedPreferences own() {
        return getSharedPreferences("host", Context.MODE_PRIVATE);
    }

    @Override protected SettingsSections sections() {
        return SettingsSections.of(SettingsSections.Section.APPEARANCE, SettingsSections.Section.CUSTOM,
                SettingsSections.Section.TRANSLATOR, SettingsSections.Section.ANKI);
    }

    @Override protected float textSizeSp() {
        return own().getFloat("font_sp", 20);
    }

    @Override protected void setTextSizeSp(float sp) {
        own().edit().putFloat("font_sp", sp).apply();
    }

    @Override protected WordCard.Config wordCardConfig() {
        return CARD;
    }

    @Override protected void addCustomSection(LinearLayout content) {
        sectionHeading(content, android.R.string.dialog_alert_title);
        TextView value = value(this);
        value.setText(own().getBoolean("auto_next", false) ? "On" : "Off");
        content.addView(settingRow(android.R.string.untitled, value, () -> {
            boolean on = !own().getBoolean("auto_next", false);
            own().edit().putBoolean("auto_next", on).apply();
            value.setText(on ? "On" : "Off");
        }));
    }

    @Override protected TranslationSettings translationSettings() {
        return new TranslationSettings() {
            private TextView value;

            @Override public View create(Activity activity, SharedPreferences settings, RowFactory rows) {
                value = value(activity);
                SharedPreferences own = own();
                return rows.create(android.R.string.search_go, value, () -> {
                    own.edit().putBoolean("glossary", !own.getBoolean("glossary", true)).apply();
                    refresh(settings.getString("dict_lang", "ru"));
                });
            }

            @Override public void refresh(String lang) {
                boolean on = own().getBoolean("glossary", true);
                value.setText(!lang.equals("ru") ? "Not available for this language" : on ? "On" : "Off");
            }
        };
    }

    @Override protected void addFooter(LinearLayout content) {
        TextView about = value(this);
        about.setText("Reader 1.0");
        content.addView(about);
    }

    /** The second line of a row, styled as the rows of the kit are. */
    private static TextView value(Context context) {
        TextView value = new TextView(context);
        value.setTextSize(16);
        value.setTextColor(context.getColor(R.color.kit_muted));
        return value;
    }
}
