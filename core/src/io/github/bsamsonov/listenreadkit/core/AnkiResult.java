package io.github.bsamsonov.listenreadkit.core;

public enum AnkiResult { ADDED, DUPLICATE, NO_ANKIDROID, NO_PERMISSION, FAILED,
    /** The note type of this name lacks fields or card templates of the kit; nothing was written. */
    NOTE_TYPE_CHANGED }
