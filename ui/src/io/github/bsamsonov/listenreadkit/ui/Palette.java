package io.github.bsamsonov.listenreadkit.ui;

import android.content.Context;

import java.util.function.IntUnaryOperator;

/**
 * The colors of the kit at one moment. A view that adds rows later keeps one: if its activity lives through a change
 * between day and night, new rows must match those already on the screen.
 */
final class Palette {
    final int surface, text, muted, accent, onAccent, selected;

    Palette(Context c) { this(c::getColor); }

    /** The value of a color resource. */
    Palette(IntUnaryOperator color) {
        surface = color.applyAsInt(R.color.kit_surface);
        text = color.applyAsInt(R.color.kit_text);
        muted = color.applyAsInt(R.color.kit_muted);
        accent = color.applyAsInt(R.color.kit_accent);
        onAccent = color.applyAsInt(R.color.kit_on_accent);
        selected = color.applyAsInt(R.color.kit_selected);
    }
}
