package io.github.bsamsonov.listenreadkit.ui;

import android.content.Context;
import android.text.TextPaint;
import android.util.TypedValue;
import android.widget.Button;

/** A button of two lines at most: a long word or a large system font makes its text smaller instead of cutting or breaking the word. */
final class FitButton extends Button {
    private static final int SP = 15;
    private static final float LINE = 1.2f;
    private final float share;

    /** share: how much of the row a button with a width of its own may take. */
    FitButton(Context c, float share) {
        super(c);
        this.share = share;
        setAllCaps(false);
        setMaxLines(2);
        setMinWidth(0);
        setMinimumWidth(0);
        setStateListAnimator(null);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        float full = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, SP, getResources().getDisplayMetrics()), size = full;
        if (MeasureSpec.getMode(widthSpec) == MeasureSpec.AT_MOST) {
            widthSpec = MeasureSpec.makeMeasureSpec((int) (MeasureSpec.getSize(widthSpec) * share), MeasureSpec.AT_MOST);
        }
        if (MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED) {
            TextPaint paint = new TextPaint(getPaint());
            float room = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight() - 2;
            paint.setTextSize(size);
            while (size > full / 4 && widest(paint) > room) paint.setTextSize(--size);   // the width does not follow the size exactly
        }
        if (MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY && MeasureSpec.getSize(heightSpec) > 0) {
            size = Math.min(size, MeasureSpec.getSize(heightSpec) / (2 * LINE));
        }
        if (Math.abs(size - getTextSize()) > 0.1f) setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        super.onMeasure(widthSpec, heightSpec);
    }

    private float widest(TextPaint paint) {
        float widest = 0;
        for (String word : getText().toString().split("\\s+")) widest = Math.max(widest, paint.measureText(word));
        return widest;
    }
}
