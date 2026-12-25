package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.DictException;
import io.github.bsamsonov.listenreadkit.core.DictInfo;
import io.github.bsamsonov.listenreadkit.core.DictStore;
import io.github.bsamsonov.listenreadkit.core.TargetLang;
import io.github.bsamsonov.listenreadkit.core.Trace;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.Formatter;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** The language of the translations: Russian is in the app, the dictionaries of the others are downloaded here. */
public final class LanguageActivity extends ThemedActivity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Row> rows = new ArrayList<>();

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setTitle(R.string.kit_settings_language);
        if (!Dicts.available(this)) {
            finish();
            return;
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(Ui.header(this, R.string.kit_settings_language, this::finish), MATCH_PARENT, WRAP_CONTENT);
        ScrollView scroll = new ScrollView(this);
        Ui.scrollbar(scroll, getColor(R.color.kit_text));
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = Ui.dp(this, 16);
        content.setPadding(padding, padding, padding, padding);
        scroll.addView(content);

        rows.add(new Row(content, null));
        try {
            for (DictInfo info : Dicts.catalog(this)) rows.add(new Row(content, info));
        } catch (IOException e) {
            Log.e("ListenReadKit", "list of dictionaries: " + Trace.of(e));
        }
        TextView note = new TextView(this);
        note.setTextColor(getColor(R.color.kit_muted));
        note.setText(R.string.kit_language_note);
        content.addView(note, MATCH_PARENT, WRAP_CONTENT);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(getColor(R.color.kit_background));
        setContentView(root);
        Ui.systemBars(getWindow());
    }

    @Override protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        Dicts.listen(this::show);
        show();
    }

    @Override protected void onPause() {
        super.onPause();
        Dicts.listen(null);
        main.removeCallbacksAndMessages(null);
    }

    private void show() {
        String current = Dicts.current(this);
        Dicts.Download download = Dicts.download();
        for (Row row : rows) row.show(current, download);
        tick();
    }

    /** The bar moves by a timer: the download reports every few kilobytes. */
    private void tick() {
        main.removeCallbacksAndMessages(null);
        Dicts.Download download = Dicts.download();
        if (download == null || !download.isRunning()) return;
        for (Row row : rows) row.progress(download);
        main.postDelayed(this::tick, 200);
    }

    private String size(long bytes) { return Formatter.formatShortFileSize(this, bytes); }

    private String why(DictInfo info, IOException error) {
        if (error instanceof DictException.Network network) {
            return getString(network.forbidden ? R.string.kit_dict_error_forbidden : R.string.kit_dict_error_network);
        }
        if (error instanceof DictException.Corrupt) return getString(R.string.kit_dict_error_corrupt);
        if (error instanceof DictException.NoSpace) return getString(R.string.kit_dict_error_space, size(DictStore.required(info)));
        return getString(R.string.kit_dict_error_save);
    }

    /** One language: its name to choose, the state of its dictionary and what can be done with it. */
    private final class Row {
        private final DictInfo info;   // null: built in
        private final String lang;
        private final RadioButton name;
        private final TextView state;
        private final ProgressBar bar;
        private final LinearLayout buttons;
        private final Button load, cancel, delete;

        Row(LinearLayout content, DictInfo info) {
            this.info = info;
            lang = info == null ? TargetLang.BUILT_IN : info.lang();
            Activity a = LanguageActivity.this;
            int indent = Ui.dp(a, 32);
            name = new RadioButton(a);
            name.setText(info == null ? TargetLang.BUILT_IN_NAME : info.name());
            name.setTextSize(18);
            name.setMinHeight(Ui.dp(a, 48));
            int accent = getColor(R.color.kit_accent), muted = getColor(R.color.kit_muted);
            name.setButtonTintList(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}}, new int[]{muted, accent}));
            name.setTextColor(getColor(R.color.kit_text));
            name.setSaveEnabled(false);
            name.setOnClickListener(v -> {
                Dicts.choose(a, lang);
                LanguageActivity.this.show();
            });
            content.addView(name, MATCH_PARENT, WRAP_CONTENT);
            state = new TextView(a);
            state.setTextColor(muted);
            state.setPaddingRelative(indent, 0, 0, 0);
            state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            content.addView(state, MATCH_PARENT, WRAP_CONTENT);
            bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(1000);
            bar.setProgressTintList(ColorStateList.valueOf(accent));
            bar.setPaddingRelative(indent, 0, 0, 0);
            content.addView(bar, MATCH_PARENT, WRAP_CONTENT);
            buttons = new LinearLayout(a);
            buttons.setPaddingRelative(indent, Ui.dp(a, 4), 0, 0);
            load = button(() -> Dicts.start(a, info));
            cancel = button(Dicts::cancel);
            cancel.setText(R.string.kit_dict_cancel);
            delete = button(this::delete);
            delete.setText(R.string.kit_dict_delete);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            params.bottomMargin = Ui.dp(a, 12);
            content.addView(buttons, params);
        }

        private Button button(Runnable action) {
            Button b = Ui.button(LanguageActivity.this, false);
            Ui.style(b, Ui.SECOND);
            b.setMinHeight(Ui.dp(LanguageActivity.this, 48));
            b.setMaxLines(2);
            b.setGravity(Gravity.CENTER);
            b.setOnClickListener(v -> action.run());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
            params.setMarginEnd(Ui.dp(LanguageActivity.this, 8));
            buttons.addView(b, params);
            return b;
        }

        private void delete() {
            try {
                Dicts.delete(LanguageActivity.this, lang);
            } catch (IOException e) {
                Log.e("ListenReadKit", "delete dictionary: " + Trace.of(e));
                Toast.makeText(LanguageActivity.this, R.string.kit_dict_error_delete, Toast.LENGTH_LONG).show();
            }
            LanguageActivity.this.show();
        }

        void show(String current, Dicts.Download download) {
            DictInfo installed = info == null ? null : Dicts.installed(LanguageActivity.this, lang);
            boolean busy = download != null && download.isRunning();
            boolean mine = download != null && download.info.lang().equals(lang);
            boolean loading = busy && mine;
            boolean update = installed != null && info.version() > installed.version();
            name.setEnabled(info == null || installed != null);
            name.setChecked(current.equals(lang));
            bar.setVisibility(loading ? View.VISIBLE : View.GONE);
            cancel.setVisibility(loading ? View.VISIBLE : View.GONE);
            load.setVisibility(info != null && !loading && (installed == null || update) ? View.VISIBLE : View.GONE);
            load.setEnabled(!busy);
            if (info != null) load.setText(getString(update ? R.string.kit_dict_update : R.string.kit_dict_download, size(info.size())));
            delete.setVisibility(installed != null && !loading ? View.VISIBLE : View.GONE);
            buttons.setVisibility(info == null ? View.GONE : View.VISIBLE);
            if (loading) progress(download);
            else if (mine) state.setText(why(info, download.error));
            else if (info == null) state.setText(R.string.kit_dict_built_in);
            else state.setText(installed == null ? getString(R.string.kit_dict_absent)
                    : getString(R.string.kit_dict_installed, size(installed.tsvSize())));
        }

        void progress(Dicts.Download download) {
            if (!download.info.lang().equals(lang)) return;
            bar.setProgress((int) (download.received * 1000 / info.size()));
            String text = getString(R.string.kit_dict_loading_file);
            if (!text.contentEquals(state.getText())) state.setText(text);   // read aloud once, not five times a second
        }
    }
}
