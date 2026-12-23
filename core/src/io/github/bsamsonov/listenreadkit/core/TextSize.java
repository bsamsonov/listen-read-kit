package io.github.bsamsonov.listenreadkit.core;

/** Text size in sp, retaining fractional values from the old pixel preference. */
@Internal
public final class TextSize {
    private TextSize() {}

    public static float fromPixels(float pixels, float scaledDensity) {
        return pixels / scaledDensity;
    }

    public static float smaller(float sp) { return Math.min(sp, Math.max(8f, sp - 1f)); }

    public static float larger(float sp) { return Math.max(sp, Math.min(120f, sp + 1f)); }
}
