package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;

public class CancelButton extends BaseButton {

    public CancelButton(String text, Callback<PlayerUIElementClickEvent> callback) {
        super(text, callback);

        setBackgroundColor(UITheme.color("button.secondary.background", 0x666666FF));
        setBorderColor(UITheme.color("button.secondary.border", 0x00000066));
        setBorder(1);
        setHoverBackgroundColor(UITheme.color("button.secondary.hoverBackground", 0x787878FF));
    }
}

