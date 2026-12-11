package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;

/** Factory for state-driven OZ Tools buttons. */
public final class AdvancedButtonFactory {
    private AdvancedButtonFactory() {
    }

    public static AdvancedButton ok(String label, Callback<PlayerUIElementClickEvent> callback) {
        return button(UITheme.color("button.positive.border", 0x00000080), UITheme.color("button.positive.background", 0x269F59FF), UITheme.color("button.positive.text", 0xFFFFFFFF), UITheme.color("button.positive.hoverBorder", 0x000000AA), UITheme.color("button.positive.hoverBackground", 0x32A05AFF), label, callback);
    }

    public static AdvancedButton cancel(String label, Callback<PlayerUIElementClickEvent> callback) {
        return button(UITheme.color("button.secondary.border", 0x00000066), UITheme.color("button.secondary.background", 0x666666FF), UITheme.color("button.secondary.text", 0xFFFFFFFF), UITheme.color("button.secondary.hoverBorder", 0x00000099), UITheme.color("button.secondary.hoverBackground", 0x787878FF), label, callback);
    }

    public static AdvancedButton danger(String label, Callback<PlayerUIElementClickEvent> callback) {
        return button(UITheme.color("button.negative.border", 0x00000080), UITheme.color("button.negative.background", 0xCC3333FF), UITheme.color("button.negative.text", 0xFFFFFFFF), UITheme.color("button.negative.hoverBorder", 0x000000AA), UITheme.color("button.negative.hoverBackground", 0xDD4444FF), label, callback);
    }

    /** Standard Plugin Manager button; replaces legacy blue info buttons. */
    public static AdvancedButton defaultButton(String label, Callback<PlayerUIElementClickEvent> callback) {
        return button(UITheme.color("button.primary.border", 0x8A6A2DFF), UITheme.color("button.primary.background", 0x201B13D8), UITheme.color("button.primary.text", 0xF4F0E6FF), UITheme.color("button.primary.hoverBorder", 0xD7AE55FF), UITheme.color("button.primary.hoverBackground", 0x342915E8), label, callback);
    }

    public static AdvancedButton custom(AdvancedButtonState... states) {
        return new AdvancedButton(states);
    }

    private static AdvancedButton button(int border, int background, int text, int hoverBorder, int hoverBackground,
            String label, Callback<PlayerUIElementClickEvent> callback) {
        return custom(new AdvancedButtonState(AdvancedBaseButton.State.DEFAULT, border, background, text, hoverBorder,
                hoverBackground, label, callback));
    }
}
