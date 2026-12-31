package de.omegazirkel.risingworld.tools.ui;

import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class NpcEditSessionTest {
    @Test public void failedPersistenceAllowsRetryAndOnlyOneSuccessfulSave() {
        var results = new ArrayList<Boolean>();
        var edit = new NpcEditSession(results::add);
        assertFalse(edit.save(() -> false));
        assertTrue(results.isEmpty());
        assertTrue(edit.save(() -> {
            assertFalse(edit.save(() -> { throw new AssertionError(); }));
            return true;
        }));
        edit.cancel();
        assertFalse(edit.save(() -> { throw new AssertionError(); }));
        assertEquals(List.of(true), results);
    }

    @Test public void disconnectDuringFailedSaveRollsBackOnce() {
        var results = new ArrayList<Boolean>();
        var edit = new NpcEditSession(results::add);
        try {
            edit.save(() -> {
                edit.cancel();
                throw new IllegalStateException("storage failed");
            });
            fail();
        } catch (IllegalStateException expected) {
            assertEquals("storage failed", expected.getMessage());
        }
        edit.cancel();
        assertFalse(edit.active());
        assertEquals(List.of(false), results);
    }
}
