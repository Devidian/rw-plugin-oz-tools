package de.omegazirkel.risingworld.tools.ui;

import java.util.List;
import java.util.function.IntConsumer;

import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.style.Overflow;
import net.risingworld.api.ui.style.Unit;

/** A tab bar for overlays whose available tabs are discovered at runtime. */
public abstract class BasePluginOverlayWithPagedTabs extends BasePluginOverlayWithTabs {
    private static final int PAGE_SIZE = 4;
    private int tabPage;

    protected BasePluginOverlayWithPagedTabs(Player player, Callback<Player> onClose) {
        super(player, onClose);
    }

    @Override
    protected final void setupTabs() {
        setupTabContainer();
    }

    /** Redraws only the tabs. Changing the tab page leaves the selected content visible. */
    protected final void showTabs(List<String> captions, int selected, IntConsumer select) {
        tabContainer.removeAllChilds();
        if (captions.isEmpty()) return;

        int lastPage = (captions.size() - 1) / PAGE_SIZE;
        tabPage = Math.min(tabPage, lastPage);
        int start = tabPage * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, captions.size());
        if (lastPage > 0) {
            addSizedTab("◀", 6, false, tabPage > 0, "tc.menu.shortcut.previousTabs", () -> {
                tabPage--;
                showTabs(captions, selected, select);
            });
        }
        for (int index = start; index < end; index++) {
            int target = index;
            addSizedTab(captions.get(index), lastPage > 0 ? 21 : 24, index == selected, true, null,
                    () -> select.accept(target));
        }
        if (lastPage > 0) {
            addSizedTab("▶", 6, false, tabPage < lastPage, "tc.menu.shortcut.nextTabs", () -> {
                tabPage++;
                showTabs(captions, selected, select);
            });
        }
    }

    private void addSizedTab(String caption, float width, boolean selected, boolean enabled, String tooltipKey,
            Runnable action) {
        OZUIElement tab = tab(caption, 0, action);
        styleTab(tab, selected);
        tab.style.width.set(width, Unit.Percent);
        tab.style.marginRight.set(2, Unit.Pixel);
        tab.style.overflow.set(Overflow.Hidden);
        if (!enabled) {
            tab.setClickable(false);
            tab.setOpacity(0.45f);
        } else if (tooltipKey != null) {
            tab.setTextTooltip(I18n.getInstance(OZTools.name).get(tooltipKey, uiPlayer));
        }
        tabContainer.addChild(tab);
    }
}
