package com.example.reader;

import io.github.bsamsonov.listenreadkit.core.Words;
import io.github.bsamsonov.listenreadkit.ui.R;
import io.github.bsamsonov.listenreadkit.ui.ThemedActivity;
import io.github.bsamsonov.listenreadkit.ui.Ui;
import io.github.bsamsonov.listenreadkit.ui.WordCard;

import android.content.Intent;
import android.os.Bundle;
import android.text.Spannable;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.view.MotionEvent;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** A few sentences; a tap on a word opens its card. */
public final class ReadingActivity extends ThemedActivity {
    static final WordCard.Config CARD = WordCard.Config.builder()
            .defaultDeck("English::Reader")
            .modelName("English Reader")
            .tags("english reader")
            .exportName("reader_words.tsv")
            .closeLabel(android.R.string.ok)
            .build();

    /** With less height than this, dp, the reader types a translation in a card which has all the room. */
    private static final int LOW_ROOM = 480;

    private TextView text;
    private WordCard card;
    private BackgroundColorSpan mark;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        Button settings = Ui.button(this, false);
        settings.setText("Settings");
        settings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));

        text = new TextView(this);
        text.setTextColor(getColor(R.color.kit_text));
        int pad = Ui.dp(this, 16);
        text.setPadding(pad, pad, pad, pad);
        text.setText("He gave up smoking last year. It was not easy. Now he runs every morning before breakfast.",
                TextView.BufferType.SPANNABLE);
        text.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_UP) tap(e.getX(), e.getY());
            return true;
        });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);

        card = new WordCard(this, this::unmark, CARD);
        LinearLayout column = new LinearLayout(this) {
            @Override protected void onMeasure(int width, int height) {
                // The padding has the system bars and the keyboard: setFitsSystemWindows
                int room = MeasureSpec.getSize(height) - getPaddingTop() - getPaddingBottom();
                int above = card.setLowRoom(room < Ui.dp(getContext(), LOW_ROOM)) ? GONE : VISIBLE;
                settings.setVisibility(above);
                scroll.setVisibility(above);
                super.onMeasure(width, height);
            }
        };
        column.setOrientation(LinearLayout.VERTICAL);
        column.setFitsSystemWindows(true);
        column.setBackgroundColor(getColor(R.color.kit_background));
        column.addView(settings, MATCH_PARENT, Ui.dp(this, 56));
        // The text and the card share the screen in halves; the buttons of the card stay at the bottom.
        column.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        column.addView(card, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        column.addView(card.buttons, MATCH_PARENT, WRAP_CONTENT);
        setContentView(column);
        Ui.systemBars(getWindow());
        WordCard.prepare(getApplicationContext());
    }

    private void tap(float x, float y) {
        String s = text.getText().toString();
        // The offset is the nearest place between two letters: one back, so that the second half of a last letter counts.
        Words word = Words.next(s, Math.max(0, text.getOffsetForPosition(x, y) - 1));
        if (word == null) return;
        unmark();
        mark = new BackgroundColorSpan(getColor(R.color.kit_selected));
        ((Spannable) text.getText()).setSpan(mark, word.start, word.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        card.open(word, "Example");
    }

    private void unmark() {
        if (mark != null) ((Spannable) text.getText()).removeSpan(mark);
    }

    @Override protected void onResume() {
        super.onResume();
        text.setTextSize(SettingsActivity.textSize(this));
        if (themeOverrideChanged()) recreate();   // day or night chosen in the settings, on Android 10 and 11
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
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(requestCode, permissions, grants);
        card.onRequestPermissionsResult(requestCode);
    }

    @Override public void onBackPressed() {
        if (card.onBack()) return;
        if (card.isOpen()) card.close();
        else super.onBackPressed();
    }
}
