package io.github.bsamsonov.listenreadkit.core;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Sections enabled by the host application, in their screen order. */
public final class SettingsSections {
    public enum Section { APPEARANCE, CUSTOM, TRANSLATOR, ANKI }

    private final Set<Section> sections;

    private SettingsSections(Set<Section> sections) {
        this.sections = sections;
    }

    /** The order of the arguments does not matter: the screen has its own, the one of {@link Section}. */
    public static SettingsSections of(Section... sections) {
        Set<Section> set = EnumSet.noneOf(Section.class);
        for (Section section : sections) set.add(section);
        return new SettingsSections(set);
    }

    public List<Section> visible() {
        return List.copyOf(sections);
    }
}
