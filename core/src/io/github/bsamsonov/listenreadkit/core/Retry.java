package io.github.bsamsonov.listenreadkit.core;

import java.util.function.Supplier;

/** A blocking action that may fail with a runtime exception and is worth repeating. */
@Internal
public final class Retry {
    private Retry() {}

    /** The result of the first attempt that does not throw, {@code failed} if all {@code attempts} do. */
    public static <T> T run(Supplier<T> action, T failed, int attempts, long pauseMs) {
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return action.get();
            } catch (RuntimeException e) {
                if (attempt == attempts) break;
                try {
                    Thread.sleep(pauseMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        return failed;
    }
}
