# Reusable overlays, player settings and privacy UI
<!-- codemap-id: rw-plugin-oz-tools/ui-settings -->

## Responsibility

Reusable overlays, player settings and privacy UI. Shared settings and UI contracts have sibling plugin consumers. Consent purpose semantics are implemented in source.

## Source and tests

- [MapLayerSettings](../../src/de/omegazirkel/risingworld/tools/bridge/MapLayerSettings.java) provides per-owner map switches and invalidation for the [admin panel](../../src/de/omegazirkel/risingworld/tools/ui/AdminPluginSettingsPanel.java).

- [InventorySidebar](../../src/de/omegazirkel/risingworld/tools/ui/InventorySidebar.java) retains per-player registrations across closes and mounts one ordered root under UITarget.Inventory only while open. [ItemSlot](../../src/de/omegazirkel/risingworld/tools/ui/ItemSlot.java) renders icons, counts and tooltips independently. [Inspector](../../src/de/omegazirkel/risingworld/tools/ui/ItemInspectorPanel.java) owns selection and validation.

- [SharedIndicatorPanel](../../src/de/omegazirkel/risingworld/tools/ui/SharedIndicatorPanel.java) routes zone icons to the optional player UIElement attribute `tools.ui.zoneIndicatorColumn` or the legacy horizontal `tools.ui.zoneIndicatorHost`. Without a host, zones stay at the lower left and never enter the upper notification panel. [Routing test](../../src-test/de/omegazirkel/risingworld/tools/ui/ZoneIndicatorTest.java).

- [`UITheme`](../../src/de/omegazirkel/risingworld/tools/ui/theme/UITheme.java) loads server-wide shared UI roles and optional local images, and lets persistent UI subscribe to palette changes. [Theme documentation](../../docs/ui-themes.md) describes discovery, fallback and reload behavior.

- [Scoped UI registration tests](../../src-test/de/omegazirkel/risingworld/tools/ui/PluginUiRegistrationTest.java) cover owner replacement, stale menu actions and exact panel generation retirement. The settings overlay removes the retired panel on the server thread.

- [`InventoryOverlayPanel`](../../src/de/omegazirkel/risingworld/tools/ui/InventoryOverlayPanel.java) attaches and replaces shortcut panels on the active Tools server-thread dispatcher. Labels default to off and both layouts expose tooltips. [InventoryShortcutLayout](../../src/de/omegazirkel/risingworld/tools/ui/InventoryShortcutLayout.java) selects the centered lower row or upward wrapping (optionally forced above per player) using debugger proportions and estimated capacity. [Layout tests](../../src-test/de/omegazirkel/risingworld/tools/ui/InventoryShortcutLayoutTest.java).
- [`PlayerPluginSettingsOverlay`](../../src/de/omegazirkel/risingworld/tools/ui/PlayerPluginSettingsOverlay.java) anchors the shared tab content between the navigation and the panel bottom.
- [`PlayerPluginSettings`](../../src/de/omegazirkel/risingworld/tools/ui/PlayerPluginSettings.java)
- [`BasePluginOverlayWithPagedTabs`](../../src/de/omegazirkel/risingworld/tools/ui/BasePluginOverlayWithPagedTabs.java) displays runtime-discovered tabs in pages above an overlay's body.
- [`ToolsPrivacyOverlay`](../../src/de/omegazirkel/risingworld/tools/ui/ToolsPrivacyOverlay.java)
- [`ExternalDataConsent`](../../src/de/omegazirkel/risingworld/tools/ExternalDataConsent.java)
- [`JsonSettingsFile`](../../src/de/omegazirkel/risingworld/tools/settings/JsonSettingsFile.java)
- [`JsonSettingsFileTest`](../../src-test/de/omegazirkel/risingworld/tools/settings/JsonSettingsFileTest.java)

See the [repository index](../README.md) for lifecycle, build and cross-repository dependencies.

The COLOR editor uses the native player picker and an explicit save. Only hexadecimal RGB values and optional empty defaults are accepted.
- [NpcPositioningOverlay](../../src/de/omegazirkel/risingworld/tools/ui/NpcPositioningOverlay.java) provides exclusive preview and rollback, world-axis movement and shared per-player steps. Consumers authorize the selected NPC and save its transform.
