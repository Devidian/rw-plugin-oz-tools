package de.omegazirkel.risingworld.tools.ui;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Serializes save, close and late client replies for one NPC on the server thread. */
final class NpcEditSession {
    private final Consumer<Boolean> cleanup;
    private boolean ended;
    private boolean saving;
    private boolean cancelRequested;

    NpcEditSession(Consumer<Boolean> cleanup) {
        this.cleanup = cleanup;
    }

    boolean active() {
        return !ended && !saving;
    }

    boolean save(BooleanSupplier persist) {
        if (!active()) return false;
        saving = true;
        boolean committed = false;
        try {
            committed = persist.getAsBoolean();
            return committed;
        } finally {
            saving = false;
            if (committed || cancelRequested) finish(committed);
        }
    }

    void cancel() {
        if (ended) return;
        if (saving) cancelRequested = true;
        else finish(false);
    }

    private void finish(boolean committed) {
        ended = true;
        cleanup.accept(committed);
    }
}
