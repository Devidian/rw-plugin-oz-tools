package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;
import net.risingworld.api.ui.style.Pivot;

/** Compact two-state switch using the same stable advanced-button surface. */
public class SwitchButton extends AdvancedBaseButton {
    private boolean state;
    private final Callback<Boolean> callback;

    public SwitchButton(boolean initialState, Callback<Boolean> callback) {
        this(initialState, "Aus", "An", callback);
    }

    public SwitchButton(boolean initialState, String offLabel, String onLabel, Callback<Boolean> callback) {
        super(
                new AdvancedButtonState(State.DEFAULT, UITheme.color("row.border", 0x7A5D2AFF), UITheme.color("switch.positiveInactive", 0x182F20FF), UITheme.color("text.secondary", 0xD8D0C0FF),
                        UITheme.color("navigation.activeBorder", 0xD7AE55FF), UITheme.color("switch.positiveInactiveHover", 0x244D30FF), "", null),
                new AdvancedButtonState(State.EXTRA_1, UITheme.color("row.border", 0x7A5D2AFF), UITheme.color("switch.negativeActive", 0x5A2424FF), UITheme.color("text.accent", 0xF2C766FF),
                        UITheme.color("navigation.activeBorder", 0xD7AE55FF), UITheme.color("switch.negativeActiveHover", 0x743030FF), offLabel, null),
                new AdvancedButtonState(State.EXTRA_2, UITheme.color("row.border", 0x7A5D2AFF), UITheme.color("switch.positiveActive", 0x1D4D2AFF), UITheme.color("text.accent", 0xF2C766FF),
                        UITheme.color("navigation.activeBorder", 0xD7AE55FF), UITheme.color("switch.positiveActiveHover", 0x286B39FF), onLabel, null));
        this.state = initialState;
        this.callback = callback;
        setPivot(Pivot.MiddleCenter);
        setSize(60, 22, false);
        setState(state ? State.EXTRA_2 : State.EXTRA_1);
    }

    @Override
    public void onClick(PlayerUIElementClickEvent event) {
        state = !state;
        setState(state ? State.EXTRA_2 : State.EXTRA_1);
        if (callback != null) {
            callback.onCall(state);
        }
    }
}
