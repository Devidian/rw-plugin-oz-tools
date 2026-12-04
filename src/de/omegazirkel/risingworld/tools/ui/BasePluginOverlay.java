package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.style.Font;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Position;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.ui.style.Unit;

public abstract class BasePluginOverlay extends OverlayBackPanel {
    private static final float PANEL_WIDTH_PERCENT = 88f;
    private static final float PANEL_HEIGHT_PIXELS = 620f;
    private static final float BODY_HEIGHT_PIXELS = 438f;

    protected float panelWidthPercent() { return PANEL_WIDTH_PERCENT; }
    protected float panelHeightPixels() { return PANEL_HEIGHT_PIXELS; }
    protected float bodyHeightPixels() { return BODY_HEIGHT_PIXELS; }

    protected static String titleLabelKey = "tc.placeholder.title";
    protected static String descLabelKey = "tc.placeholder.desc";
    protected static String legendLabelKey = "tc.placeholder.legend";

    protected abstract I18n t();

    protected String titleText() {
        return t().get(titleLabelKey, uiPlayer);
    }

    protected String descriptionText() {
        return t().get(descLabelKey, uiPlayer);
    }

    protected String legendText() {
        return t().get(legendLabelKey, uiPlayer);
    }

    protected OZUIElement panel;
    protected OZUIElement body;
    
    protected Callback<Player> onClose;

    public BasePluginOverlay(Player player, Callback<Player> onClose){
        super(player);
        this.onClose = onClose;
    }

    protected void rebuild() {
        removeAllChilds();
        panel = new OZUIElement();
        panel.setPivot(Pivot.MiddleCenter);
        panel.setPosition(50f, 50f, true);
        panel.style.width.set(panelWidthPercent(), Unit.Percent);
        panel.style.height.set(panelHeightPixels(), Unit.Pixel);
        panel.setBackgroundColor(0, 0, 0, 0.86f);
        panel.setBorderColor(0.95f, 0.75f, 0.25f, 0.6f);
        panel.setBorder(1);
        panel.setBorderEdgeRadius(6, false);
        addChild(panel);

        setupHeader();
        setupBodyContainer();
        setupFooter();
    }

    private void setupHeader() {
        UILabel title = new UILabel(titleText());
        title.setPivot(Pivot.UpperLeft);
        title.setPosition(24, 18, false);
        title.setFont(Font.DefaultBold);
        title.setFontSize(24);
        panel.addChild(title);

        UILabel subtitle = new UILabel(descriptionText());
        subtitle.setPivot(Pivot.UpperLeft);
        subtitle.setPosition(24, 52, false);
        subtitle.setFont(Font.Default);
        subtitle.setFontSize(12);
        panel.addChild(subtitle);

        AdvancedButton closeButton = AdvancedButtonFactory.defaultButton("X", event -> close());
        closeButton.setTextTooltip(I18n.getInstance(OZTools.name).get("tc.btn.close", uiPlayer));
        closeButton.setPivot(Pivot.UpperRight);
        closeButton.style.position.set(Position.Absolute);
        closeButton.style.right.set(0, Unit.Pixel);
        closeButton.style.top.set(20, Unit.Pixel);
        closeButton.setSize(34, 34, false);
        closeButton.setBorder(1);
        closeButton.setBorderColor(0.95f, 0.75f, 0.25f, 0.54f);
        closeButton.setBorderEdgeRadius(4, false);
        closeButton.setBackgroundColor(0.12f, 0.10f, 0.08f, 0.9f);
        closeButton.setHoverBackgroundColor(0x611F1AF2);
        UILabel closeLabel = new UILabel("X");
        closeLabel.setPivot(Pivot.MiddleCenter);
        closeLabel.setPosition(50, 50, true);
        closeLabel.setSize(100, 100, true);
        closeLabel.setFont(Font.DefaultBold);
        closeLabel.setFontSize(18);
        closeLabel.setTextAlign(TextAnchor.MiddleCenter);
        closeButton.addChild(closeLabel);
        panel.addChild(closeButton);
    }

    private void setupBodyContainer() {
        body = new OZUIElement();
        body.setPivot(Pivot.UpperLeft);
        body.setPosition(24, 124, false);
        body.style.width.set(96, Unit.Percent);
        body.style.height.set(bodyHeightPixels(), Unit.Pixel);
        body.setBackgroundColor(0.08f, 0.08f, 0.08f, 0.55f);
        body.setBorder(1);
        body.setBorderColor(0.95f, 0.75f, 0.25f, 0.48f);
        body.setBorderEdgeRadius(4, false);
        panel.addChild(body);
    }

    private void setupFooter() {
        UILabel legend = new UILabel(legendText());
        legend.setPivot(Pivot.LowerLeft);
        legend.setPosition(24, panelHeightPixels() - 18, false);
        legend.setFontSize(12);
        panel.addChild(legend);
    }

    protected void close() {
        uiPlayer.removeUIElement(this);
        uiPlayer.closeAllActiveUIWindows();
        onClose.onCall(uiPlayer);
    }
}
