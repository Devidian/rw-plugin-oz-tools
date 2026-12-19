package de.omegazirkel.risingworld.tools.ui;

/** Inventory-layer geometry from the native debugger. The SDK exposes no child bounds or UI scale. */
record InventoryShortcutLayout(boolean above, int rows, int rowHeight, boolean scroll) {
    static final float WIDTH_PERCENT = 56;
    static final float LEFT_PERCENT = (100 - WIDTH_PERCENT) / 2;
    static final float FAR_EDGE_PERCENT = 82.4f;
    static final int MARGIN = 4;
    static final int LABEL_WIDTH = 75;
    static final int BUTTON_SIZE = 52;
    static final int LABEL_HEIGHT = 14;

    static InventoryShortcutLayout measure(int count, boolean labels, int width, int height) {
        return measure(count, labels, width, height, false);
    }

    static InventoryShortcutLayout measure(int count, boolean labels, int width, int height, boolean alwaysAbove) {
        // The reference capture maps 1440 screen pixels to 1080 UI units.
        int uiHeight = height > 0 ? Math.min(height, 1080) : 720;
        double uiWidth = width > 0 && height > 0 ? (double) width * uiHeight / height : 0;
        int cellWidth = (labels ? LABEL_WIDTH : BUTTON_SIZE) + 2 * MARGIN;
        int cellHeight = BUTTON_SIZE + (labels ? LABEL_HEIGHT : 0) + 2 * MARGIN;
        int columns = Math.max(1, (int) (uiWidth * WIDTH_PERCENT / 100 / cellWidth));
        int rows = (count + columns - 1) / columns;
        // Reserve the bottom 8% for the hotbar and leave a margin at each edge.
        boolean above = alwaysAbove || count >= 15 || rows > 1 || cellHeight + 2 * MARGIN > uiHeight * .096;
        return new InventoryShortcutLayout(above, rows, cellHeight, rows * cellHeight + 2 * MARGIN > uiHeight * .176);
    }
}
