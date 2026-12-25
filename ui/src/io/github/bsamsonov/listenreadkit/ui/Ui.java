package io.github.bsamsonov.listenreadkit.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ImageSpan;
import android.view.HapticFeedbackConstants;
import android.view.Gravity;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Looks shared by the screens and the word card; the colors are in res/values*. */
public final class Ui {
    private Ui() {}

    public static int dp(Context c, int n) { return (int) (n * c.getResources().getDisplayMetrics().density); }

    public static float pixelsToSp(Context c, float pixels) {
        return Compat.pixelsToSp(pixels, c.getResources().getDisplayMetrics());
    }

    public static void systemBars(Window window) {
        Context c = window.getContext();
        window.setStatusBarColor(c.getColor(R.color.kit_background));
        window.setNavigationBarColor(c.getColor(R.color.kit_background));
        Compat.lightBars(window, !ThemedActivity.isNight(c.getResources().getConfiguration()));
    }

    /** Common header for the full-screen settings and contents; no Back button if close is null. */
    public static LinearLayout header(Context c, int title, Runnable close) {
        LinearLayout header = new LinearLayout(c);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(c, 64));
        header.setPaddingRelative(0, 0, dp(c, 12), 0);
        header.setBackgroundColor(c.getColor(R.color.kit_surface));
        if (close == null) {
            header.setPaddingRelative(dp(c, 16), 0, dp(c, 12), 0);
        } else {
            Button back = button(c, false);
            back.setText("←");
            back.setTextSize(28);
            back.setPadding(0, 0, 0, 0);
            back.setContentDescription(c.getText(R.string.kit_back));
            back.setOnClickListener(v -> close.run());
            header.addView(back, dp(c, 56), dp(c, 64));
        }
        TextView heading = new TextView(c);
        heading.setText(title);
        heading.setTextSize(22);
        heading.setTextColor(c.getColor(R.color.kit_text));
        heading.setAccessibilityHeading(true);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        // One line, smaller when the icons and a large font leave little room.
        heading.setMaxLines(1);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        heading.setAutoSizeTextTypeUniformWithConfiguration(16, 22, 1, TypedValue.COMPLEX_UNIT_SP);
        header.addView(heading, new LinearLayout.LayoutParams(0, dp(c, 64), 1));
        return header;
    }

    /** A button with only an icon, in the color of the text; the description is also its tooltip. */
    public static ImageButton iconButton(Context c, int icon, int description) {
        Palette p = new Palette(c);
        return iconButton(c, icon, description, p, p.text);
    }

    static ImageButton iconButton(Context c, int icon, int description, Palette p, int color) {
        ImageButton button = new ImageButton(c);
        button.setImageResource(icon);
        button.setImageTintList(ColorStateList.valueOf(color));
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setPadding(0, 0, 0, 0);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(p.selected), null, filled(c, p.accent, 24)));
        button.setContentDescription(c.getText(description));
        button.setTooltipText(c.getText(description));
        return button;
    }

    /** A thin rounded scroll thumb in the text colour, a third opaque, with no track. */
    public static void scrollbar(View view, int textColor) {
        Context c = view.getContext();
        GradientDrawable thumb = new GradientDrawable();
        thumb.setColor((textColor & 0x00FFFFFF) | 0x55000000);
        thumb.setCornerRadius(dp(c, 2));
        view.setVerticalScrollbarThumbDrawable(new InsetDrawable(thumb, dp(c, 1), 0, dp(c, 2), 0));
        view.setVerticalScrollbarTrackDrawable(null);
        view.setScrollBarSize(dp(c, 6));
        view.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
    }

    public static GradientDrawable rounded(Context c, int color, int radiusDp) {
        return filled(c, c.getColor(color), radiusDp);
    }

    /** The same for the value of a color. */
    static GradientDrawable filled(Context c, int value, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(value);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static final int MAIN = 0, SECOND = 1;
    static final int PLAIN = 2;
    public static final int OUTLINE = 3;
    /** Height in dp of the buttons pressed on the run. */
    public static final int BIG = 64;

    public static Button button(Context c, boolean main) { return button(c, main, new Palette(c)); }

    static Button button(Context c, boolean main, Palette p) {
        Button b = new Button(c);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setMaxLines(1);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setStateListAnimator(null);
        style(b, main ? MAIN : PLAIN, p);
        return b;
    }

    public static Button bigButton(Context c, boolean main) { return bigButton(c, main, new Palette(c)); }

    static Button bigButton(Context c, boolean main, Palette p) {
        Button b = button(c, main, p);
        b.setTextSize(20);
        style(b, main ? MAIN : SECOND, p);
        b.setPadding(0, 0, 0, 0);
        return b;
    }

    /** MAIN is filled, SECOND pale, PLAIN only text, OUTLINE has a border. */
    public static void style(Button b, int style) { style(b, style, new Palette(b.getContext())); }

    static void style(Button b, int style, Palette p) {
        if (Integer.valueOf(style).equals(b.getTag())) return;
        b.setTag(style);
        Context c = b.getContext();
        boolean main = style == MAIN;
        int on = main ? p.onAccent : p.accent;
        int off = p.muted;
        b.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{main ? on : off, on}));
        GradientDrawable shape = filled(c, p.accent, 22);
        shape.setColor(main ? new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{off, p.accent})
                : ColorStateList.valueOf(style == SECOND ? p.selected : 0));
        if (style == OUTLINE) shape.setStroke(dp(c, 1), on);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(p.selected), shape,
                filled(c, p.accent, 22)));
        b.setPadding(dp(c, 16), 0, dp(c, 16), 0);
    }

    /** The icon next to the text, not at the edge of a wide button; as high as the capitals, in the color of the text. */
    public static CharSequence withIcon(Context c, int icon, String text) {
        SpannableString s = new SpannableString("i  " + text);
        Drawable d = c.getDrawable(icon).mutate();
        d.setTint(c.getColor(R.color.kit_on_accent));
        d.setBounds(0, 0, dp(c, 24), dp(c, 24));
        s.setSpan(new ImageSpan(d, ImageSpan.ALIGN_CENTER), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    /** "Hit": the strongest of the short ones that need no permission. Silent if the phone's touch vibration is off. */
    public static void buzz(View v) { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); }
}
