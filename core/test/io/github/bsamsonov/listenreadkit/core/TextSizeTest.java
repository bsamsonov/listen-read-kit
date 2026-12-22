package io.github.bsamsonov.listenreadkit.core;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class TextSizeTest {
    public static void main(String[] args) {
        eq(65f, TextSize.fromPixels(65, 1f));
        eq(20f, TextSize.fromPixels(60, 3f));
        eq(20f, TextSize.fromPixels(80, 4f));
        for (float density : new float[]{1f, 1.5f, 2.75f, 3f, 4.5f}) {
            for (int pixels : new int[]{40, 65, 120}) {
                float sp = TextSize.fromPixels(pixels, density);
                eq(pixels, Math.round(sp * density));
            }
        }
        float migrated = TextSize.fromPixels(65, 3f);
        eq(migrated + 1, TextSize.larger(migrated));
        eq(migrated - 1, TextSize.smaller(migrated));
        eq(8f, TextSize.smaller(8f));
        eq(120f, TextSize.larger(120f));
        // A legacy value outside the normal range stays unchanged until the user moves it toward the range.
        eq(6f, TextSize.smaller(6f));
        eq(7f, TextSize.larger(6f));
        eq(130f, TextSize.larger(130f));
        eq(129f, TextSize.smaller(130f));
        System.out.println("TextSizeTest: OK");
    }
}
