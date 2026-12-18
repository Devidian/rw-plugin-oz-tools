package de.omegazirkel.risingworld.tools.ui;

import static de.omegazirkel.risingworld.tools.PluginUpdateService.TOOLS_NAME;
import static org.junit.Assert.assertEquals;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import de.omegazirkel.risingworld.tools.PluginUpdateService.Result;
import de.omegazirkel.risingworld.tools.PluginUpdateService.State;

public class PluginUpdateActionsTest {
    private final Result update = new Result("1", "2", "", "", State.UPDATE_AVAILABLE, 0);
    private final Map<String, Result> results = Map.of(TOOLS_NAME, update, "B", update, "A", update);

    @Test public void toolsMustSucceedBeforeAnyDependentAndReloadIsLast() {
        var order = PluginUpdateActions.pendingUpdates(List.of("B", TOOLS_NAME, "A", TOOLS_NAME), results);
        var started = new ArrayList<String>();
        var callbacks = new ArrayList<Runnable>();
        PluginUpdateActions.stageUpdates(order, (name, success) -> {
            started.add(name);
            callbacks.add(success);
        }, () -> started.add("reload"));
        assertEquals(List.of(TOOLS_NAME), started);
        callbacks.get(0).run();
        assertEquals(List.of(TOOLS_NAME, "B"), started);
        callbacks.get(1).run();
        assertEquals(List.of(TOOLS_NAME, "B", "A"), started);
        callbacks.get(2).run();
        assertEquals(List.of(TOOLS_NAME, "B", "A", "reload"), started);
    }

    @Test public void stalePrerequisiteBlocksBatchAndOtherSelectionsKeepOrder() {
        assertEquals(List.of(), PluginUpdateActions.pendingUpdates(List.of("B", TOOLS_NAME), Map.of("B", update)));
        assertEquals(List.of("B", "A"), PluginUpdateActions.pendingUpdates(List.of("B", "unknown", "A"), results));
        assertEquals(List.of("A"), PluginUpdateActions.pendingUpdates(List.of("A"), results));
    }
}
