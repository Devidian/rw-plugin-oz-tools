package de.omegazirkel.risingworld.tools.ui.table;

import java.util.List;

import de.omegazirkel.risingworld.tools.ui.OZUIElement;
import net.risingworld.api.ui.UIScrollView;
import net.risingworld.api.ui.UIScrollView.ScrollViewMode;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Unit;

public class TableScrollView extends OZUIElement {

    private static final float HEADER_HEIGHT = 36;

    private OZUIElement headerContainer;
    private TableHeaderRow headerRow;
    private UIScrollView scrollView;
    private OZUIElement content;

    private float rowHeight = 30; // default
    private float rowGap = 2; // default

    public TableScrollView(List<String> headers, List<Float> widths) {
        buildUI(headers, widths);
    }

    private void buildUI(List<String> headers, List<Float> widths) {

        this.setSize(100, 100, true);
        this.setPivot(Pivot.UpperLeft);

        // Header
        headerContainer = new OZUIElement();
        // Match the deliberately narrowed scroll content so header and body
        // column boundaries remain visually aligned.
        headerContainer.style.width.set(99, Unit.Percent);
        headerContainer.style.height.set(HEADER_HEIGHT, Unit.Pixel);
        headerContainer.setPivot(Pivot.UpperLeft);

        headerRow = new TableHeaderRow(headers, widths);
        headerRow.setPivot(Pivot.UpperLeft);
        headerContainer.addChild(headerRow);

        this.addChild(headerContainer);

        // ScrollView
        scrollView = new UIScrollView(ScrollViewMode.Vertical);
        scrollView.setPivot(Pivot.UpperLeft);
        scrollView.setPosition(0, HEADER_HEIGHT, false);
        scrollView.setSize(100, 100, true);

        // Inner content where rows go
        content = new OZUIElement();
        content.setPivot(Pivot.UpperLeft);
        // Keep the scroll content narrower than the viewport so the client does
        // not expose a horizontal scrollbar for percent-width table rows.
        content.setSize(99, 0, true);
        content.setPosition(0, 0, false);

        scrollView.addChild(content);
        this.addChild(scrollView);
        scrollView.getHorizontalPageSize();
    }

    /** Extend the header background to the viewport edge while keeping its columns aligned with the scroll content. */
    public void setFlushHeader() {
        headerContainer.setPosition(0, 0, false);
        headerContainer.style.width.set(100, Unit.Percent);
        headerRow.style.width.set(99, Unit.Percent);
        headerRow.setBackgroundColor(0, 0, 0, 0);
        headerRow.setBorder(0);
        headerContainer.setBackgroundColor(de.omegazirkel.risingworld.tools.ui.theme.UITheme.color("table.headerBackground", 0x262626FF));
        headerContainer.setBorder(1);
        headerContainer.setBorderColor(de.omegazirkel.risingworld.tools.ui.theme.UITheme.color("table.headerBorder", 0xFFFFFF3F));
    }

    public void addRow(TableRow row) {
        float height = (Math.max(row.style.height.get(), rowHeight) + rowGap);
        float y = rowGap + content.getChildCount() * height;

        row.setPosition(0f, y, false);
        content.addChild(row);

        // Content height grows automatically
        content.style.height.set((content.getChildCount() * (rowHeight + rowGap)), Unit.Pixel);
    }

    public OZUIElement getRoot() {
        return this;
    }

    public void setScrollBodyHeight(float heightPixels) {
        scrollView.style.height.set(heightPixels, Unit.Pixel);
        style.height.set(HEADER_HEIGHT + heightPixels, Unit.Pixel);
    }
}
