package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;

public class DangerButton extends BaseButton {

    public DangerButton(String text, Callback<PlayerUIElementClickEvent> callback) {
        super(text, callback);

        setBackgroundColor(UITheme.color("button.negative.background", 0xCC3333FF));
        setBorderColor(UITheme.color("button.legacy.confirmationBorder", 0x0000007F));
        setBorder(1);
        setHoverBackgroundColor(UITheme.color("button.negative.hoverBackground", 0xDD4444FF));
    }
}

