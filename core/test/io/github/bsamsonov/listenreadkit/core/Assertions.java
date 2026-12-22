package io.github.bsamsonov.listenreadkit.core;

import java.util.Objects;

public final class Assertions {
    private Assertions() {}

    public static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("expected <" + expected + ">, got <" + actual + ">");
    }
}
