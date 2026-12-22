package io.github.bsamsonov.listenreadkit.core;

import java.util.List;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;
import static io.github.bsamsonov.listenreadkit.core.SettingsSections.Section.*;

final class SettingsSectionsTest {
    public static void main(String[] args) {
        eq(List.of(APPEARANCE, ANKI), SettingsSections.of(ANKI, APPEARANCE).visible());
        eq(List.of(APPEARANCE, CUSTOM, TRANSLATOR, ANKI), SettingsSections.of(ANKI, TRANSLATOR, CUSTOM, APPEARANCE).visible());
        eq(List.of(CUSTOM), SettingsSections.of(CUSTOM, CUSTOM).visible());
        eq(List.of(), SettingsSections.of().visible());
        System.out.println("SettingsSectionsTest: OK");
    }
}
