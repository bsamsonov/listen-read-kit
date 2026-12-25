package io.github.bsamsonov.listenreadkit.core;

/** Why a file was not written, as far as the reader can do something about it. */
@Internal
public final class SaveTrouble {
    private SaveTrouble() {}

    /** Java has no exception of its own for a full disk: only the text of the system tells it. */
    public static boolean noSpace(Throwable e) {
        for (int depth = 0; e != null && depth < 8; depth++, e = e.getCause()) {
            String text = String.valueOf(e.getMessage());
            if (text.contains("ENOSPC") || text.contains("No space left") || text.contains("EDQUOT")) return true;
        }
        return false;
    }
}
