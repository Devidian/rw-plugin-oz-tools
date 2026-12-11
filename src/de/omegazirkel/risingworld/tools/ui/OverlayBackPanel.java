package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.style.Pivot;

public abstract class OverlayBackPanel extends OZUIElement {

    protected Player uiPlayer = null;

    public OverlayBackPanel(Player uiPlayer) {
        setPivot(Pivot.UpperLeft);
        setSize(100, 100, true);
        this.setBackgroundColor(UITheme.color("overlay.backdrop", 0x00000066));
        this.uiPlayer = uiPlayer;
    }
}
