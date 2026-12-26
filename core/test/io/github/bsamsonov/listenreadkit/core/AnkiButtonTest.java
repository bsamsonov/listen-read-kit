package io.github.bsamsonov.listenreadkit.core;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class AnkiButtonTest {
    public static void main(String[] args) {
        AnkiButton button = new AnkiButton();
        eq(false, button.visible());   // no AnkiDroid: no button
        eq(false, button.enabled(true, false, ""));
        button.available(true);
        eq(true, button.visible());
        eq(false, button.enabled(false, false, ""));   // it waits for a translation in its place
        eq(true, button.enabled(true, false, ""));
        eq(true, button.enabled(false, true, "own"));
        eq(false, button.enabled(true, true, ""));     // the field has been emptied

        for (AnkiResult result : AnkiResult.values()) {
            button.changed();
            button.sent();
            eq(false, button.enabled(true, false, ""));   // no second tap while AnkiDroid is asked
            button.answered(result);
            boolean there = result == AnkiResult.ADDED || result == AnkiResult.DUPLICATE;
            eq(!there, button.enabled(true, false, ""));
            eq(!there, AnkiButton.refused(result));   // told even if the card shows another word by then
            eq(there, button.isSent());
        }

        button.sent();
        button.changed();   // another sense is chosen before the answer
        eq(false, button.isSent());   // so "Added" is not told of it
        button.answered(AnkiResult.ADDED);
        eq(true, button.enabled(true, false, ""));
        button.sent();
        eq(true, button.enabled(true, true, "corrected"));
        eq("give up: Not added", AnkiButton.refusal("give up", "Not added"));
        eq("the most perfect reasoning an…: Not added",
                AnkiButton.refusal("the most perfect reasoning and observing machine", "Not added"));
        button.available(false);
        eq(false, button.visible());
        System.out.println("AnkiButtonTest: OK");
    }
}
