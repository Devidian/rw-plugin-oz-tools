package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.assets.TextureAsset;
import net.risingworld.api.objects.Item;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.ScaleMode;
import net.risingworld.api.ui.style.StyleKeyword;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.ui.style.Unit;

/** Passive by default. Consumers may enable click/drop and override the native callbacks. */
public class ItemSlot extends OZUIElement {
    private final UILabel quantity = new UILabel("");

    public ItemSlot(int width, int height) {
        setSize(width, height, false);
        setBorder(1);
        setBorderColor(UITheme.color("container.border", 0xF2BF407A));
        setBackgroundColor(UITheme.color("input.background", 0x10100EE8));
        style.backgroundImageScaleMode.set(ScaleMode.ScaleToFit);
        quantity.setPickable(false);
        quantity.setRichTextEnabled(false);
        quantity.setPivot(Pivot.UpperLeft);
        quantity.setPosition(0, 0, false);
        quantity.setSize(100, 100, true);
        quantity.style.paddingRight.set(3, Unit.Pixel);
        quantity.style.paddingBottom.set(2, Unit.Pixel);
        quantity.setTextAlign(TextAnchor.LowerRight);
        quantity.setFontSize(14);
        quantity.setFontColor(0xFFFFFFFF);
        addChild(quantity);
    }

    public void showItem(Item item, String language) {
        showItemWithTooltip(item, item.getLocalizedName(language));
    }

    /** Pass null to disable the tooltip for this content. No item handle is retained. */
    public void showItemWithTooltip(Item item, String tooltip) {
        int count = item.getStack();
        showCustom(icon(item), count > 1 ? Integer.toString(count) : "", tooltip);
    }

    public void showCustom(TextureAsset image, String label, String tooltip) {
        // StyleKeyword.None alone leaves the previous TextureAsset referenced by StyleImage.
        style.backgroundImage.set(image);
        if (image == null) style.backgroundImage.set(StyleKeyword.None);
        quantity.setText(label == null ? "" : label);
        setTextTooltip(tooltip == null ? "" : tooltip);
        updateStyle();
    }

    public void clear() {
        showCustom(null, "", null);
    }

    private static TextureAsset icon(Item item) {
        int variant = item.getVariant();
        if (item instanceof Item.ConstructionItem construction && construction.getConstructionDefinition() != null)
            return construction.getConstructionDefinition().getIcon(variant);
        if (item instanceof Item.ObjectItem object && object.getObjectDefinition() != null)
            return object.getObjectDefinition().getIcon(variant);
        if (item instanceof Item.ClothingItem clothing && clothing.getClothingDefinition() != null)
            return clothing.getClothingDefinition().getIcon(variant);
        return item.getDefinition() == null ? null : item.getDefinition().getIcon(variant);
    }
}
