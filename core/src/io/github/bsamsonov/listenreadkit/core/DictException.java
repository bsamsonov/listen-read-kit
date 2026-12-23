package io.github.bsamsonov.listenreadkit.core;

import java.io.IOException;

@Internal
public abstract class DictException extends IOException {
    private DictException(String message, Throwable cause) {
        super(message, cause);
    }

    public static final class Network extends DictException {
        final boolean retryable;
        /**
         * Android gives the app no sockets at all. Android 10 does so after an update from a version without the network
         * permission, until the phone restarts.
         */
        public final boolean forbidden;

        Network(IOException cause) {
            super("Dictionary network error: " + cause.getMessage(), cause);
            // A failed lookup of the host hides the reason one or two causes below
            boolean denied = false;
            Throwable t = cause;
            for (int depth = 0; t != null && depth < 8; depth++, t = t.getCause()) {
                denied |= String.valueOf(t.getMessage()).contains("EPERM");
            }
            forbidden = denied;
            retryable = !forbidden;
        }

        Network(String message) {
            super(message, null);
            retryable = forbidden = false;
        }
    }

    public static final class Corrupt extends DictException {
        Corrupt(String message) {
            this(message, null);
        }

        Corrupt(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static final class NoSpace extends DictException {
        NoSpace() {
            super("Not enough space to install dictionary", null);
        }
    }

    public static final class Cancelled extends DictException {
        Cancelled() {
            super("Dictionary download cancelled", null);
        }
    }
}
