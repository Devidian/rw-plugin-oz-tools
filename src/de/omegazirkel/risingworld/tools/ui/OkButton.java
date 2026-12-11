package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;

public class OkButton extends BaseButton {

    public OkButton(String text, Callback<PlayerUIElementClickEvent> callback) {
        super(text, callback);

        setBackgroundColor(UITheme.color("button.legacy.positiveBackground", 0x26A559FF));
        setBorderColor(UITheme.color("button.legacy.confirmationBorder", 0x0000007F));
        setBorder(1);
        setHoverBackgroundColor(UITheme.color("button.positive.hoverBackground", 0x32A05AFF));
    }
}

