package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.WordDict;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Tells the reader that a translation has come from ChatGPT: above the one that was added, with Undo, or under the field where one is
 * offered in place of the reader's own. It remembers only the entry that was added. An edit makes another entry, so the mark goes by itself.
 */
final class AnswerMark {
    private final Palette colors;
    private final TextView former;
    private WordDict.Entry added;
    private View undo;

    /** {@code former}: a line under the field, for the translation the new text would replace. */
    AnswerMark(Palette colors, TextView former) {
        this.colors = colors;
        this.former = former;
        int side = Ui.dp(former.getContext(), 12);
        former.setPaddingRelative(side, 0, side, side / 2);
        former.setTextColor(colors.accent);
        former.setVisibility(View.GONE);
    }

    void added(WordDict.Entry entry) { added = entry; }

    boolean isAdded(WordDict.Entry entry) { return entry == added; }

    void offeredInPlaceOf(WordDict.Entry entry) {
        List<String> all = new ArrayList<>();
        for (WordDict.Sense sense : entry.senses) all.add(sense.translations);
        former.setText(former.getContext().getString(R.string.kit_offered_by_chatgpt, String.join("; ", all)));
        former.setVisibility(View.VISIBLE);
    }

    void fieldClosed() { former.setVisibility(View.GONE); }

    /** On its way to AnkiDroid the word cannot be taken back any more. The rows below stay in their place. */
    void sent() {
        added = null;
        if (undo != null) undo.setVisibility(View.INVISIBLE);
    }

    View heading(TextView caption, Button undo) {
        this.undo = undo;
        LinearLayout heading = new LinearLayout(caption.getContext());
        heading.setGravity(Gravity.CENTER_VERTICAL);
        int side = Ui.dp(caption.getContext(), 12);
        caption.setText(R.string.kit_added_from_chatgpt);
        caption.setTextColor(colors.accent);
        caption.setTypeface(Typeface.DEFAULT_BOLD);
        caption.setPaddingRelative(side, 0, side, 0);
        heading.addView(caption, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        undo.setMinimumWidth(Ui.dp(caption.getContext(), 88));
        var place = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        place.setMarginEnd(side / 2);   // clear of the scroll bar
        heading.addView(undo, place);
        return heading;
    }
}
