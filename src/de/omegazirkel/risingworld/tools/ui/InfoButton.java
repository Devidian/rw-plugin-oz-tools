package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;

public class InfoButton extends BaseButton {

    public InfoButton(String text, Callback<PlayerUIElementClickEvent> callback) {
        super(text, callback);

        setBackgroundColor(UITheme.color("button.info.background", 0x3366E5FF));
        setBorderColor(UITheme.color("button.info.border", 0x00000066));
        setBorder(1);
        setHoverBackgroundColor(UITheme.color("button.info.hoverBackground", 0x3F70FFFF));
    }
}

