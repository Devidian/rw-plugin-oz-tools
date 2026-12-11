# OZ Tools UI themes

OZ Tools loads a server-wide theme from `themes/<name>/theme.json` in its data directory. On startup it creates `themes/oz-default/theme.json` from the bundled reference if it does not exist. An existing file is never overwritten. The Plugin Settings page lists the available directories under **Appearance**. Select a theme and reload settings. Newly opened UI uses the selected theme. Close and reopen existing UI to refresh its colors. The inventory wallet subscribes to palette changes and updates while players stay connected.

Use **oz-debug** for visual checks. It is installed alongside the default and overrides every documented color role with a contrasting test color. Open a new UI after selecting it and look for elements that retain their previous colors. Restore **oz-default** or the previous theme after the check. Individual game-native controls and UI drawn independently by other plugins can retain their own styling.

The [bundled reference file](../src/main/resources/themes/oz-default/theme.json) lists every supported color role and its default value. Colors are strings in `#RRGGBB` or `#RRGGBBAA` format. Alpha is the last component and defaults to `FF`. A theme may define only the roles it wants to change. Missing or invalid colors retain the corresponding original color. Missing directories or files and malformed JSON use the original colors and are logged.

```json
{
  "colors": {
    "panel.background": "#182238DD",
    "button.primary.background": "#334477FF"
  },
  "images": {
    "panel.background": "images/panel.png"
  }
}
```

The `images` object accepts local paths relative to the selected theme directory for `panel.background`, `container.background`, and the Plugin Manager's `navigation.panelBackground`. Images use the native texture loader and are cropped to fill. Missing, invalid and unsupported files fall back to the configured color. Absolute paths, traversal and symbolic links escaping the theme directory are rejected. No network access is required.

The theme applies to OZ Tools shared components that use these roles. Other plugins can adopt the public `UITheme.color` and `UITheme.applyBackground` helpers incrementally. Each role has a caller-supplied fallback for compatibility. GPS, Land Claim, Wallet, Shop, and Marketplace use their own role prefixes for custom surfaces. Reopen the relevant UI or reconnect if a persistent HUD is still showing its previous colors.
