package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class TraceTest {
    public static void main(String[] args) {
        String text = Trace.of(new IllegalStateException("secret word", new IOException("/storage/secret.tsv")));
        eq(false, text.contains("secret"));
        eq(true, text.startsWith("java.lang.IllegalStateException\n    at " + TraceTest.class.getName() + ".main"));
        eq(true, text.contains("\n  caused by java.io.IOException"));
        eq("", Trace.of(null));
        System.out.println("TraceTest: OK");
    }
}
