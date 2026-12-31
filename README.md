# OZTools (Tools for other plugins)

WalletBridge.commerceBalances forwards the viewer, overlay panel, relevant currency codes and optional account to Wallet. It returns no view when the provider is unavailable.

[Local map setup / Karteneinrichtung](https://github.com/Devidian/rw-plugin-oz-renderer/blob/main/SETUP.md)

[Map layer API](docs/map-layers.md) supports optional viewer-specific map providers without a dependency on OZ Map.
Admins can enable individual registered map layers in each provider plugin’s settings. All layers are available by default subject to player access.
Requires Rising World 0.9.4.5. Batch updates verify and install Tools first. If that fails, the remaining plugins stay untouched. The installer remembers its catalog across restarts and lists Inventory Utils. Color selection, button styling and area boundaries have been corrected.

Open **Privacy** in the plugin shortcut menu or run `/ozt privacy`. The overlay shows one tab per active external purpose. Players can review, grant, or withdraw permission in those tabs or in the external-data section of `/ozt config`. Admins can list declined decisions with `/ozt privacy PAGE` or open **Declined approvals** from the shortcut menu. A pending choice produces one native information dialog on login; a declined choice produces a native warning on each login. Declining never disconnects the player, even if an older world settings file still contains `privacy.rejectAction=kick`. The admin UI labels for WebSockets and plugin routes are localized in German and English.

`DiscordBridge.sendTextMessage(message, channelId, image, topic)` optionally routes plugin events to a Discord thread. It returns `false` and logs a warning if the installed Discord Connect lacks the topic API. The existing overloads retain direct-channel delivery. Install this Tools build before consumers that use the new overload.

**Build baseline:** JDK 25 (`--release 25`) and the bundled Rising World PluginAPI 0.9.4.5 JAR.

The authenticated Manager GameConnector advertises `gameDefinitionsV1` for item,
NPC and clothing catalogs. Each category exposes the exact native game version and build,
the independent format version, and a SHA-256 fingerprint of the ordered
identifier and localized-name data. A catalog request must match this metadata.
Plugins can register their own versioned request handlers through
`OZTools.registerGameConnectorRequest`. Handlers run on the game server thread.
For file transfers, `OZTools.registerGameConnectorDocumentRequest` opts a handler into a 4 MiB UTF-8 frame limit in each direction. Regular handlers retain 128 KiB requests and 1 MiB responses. The peer must also support the larger frame.
Close the returned registration when the feature is disabled or unloaded.

External-data purpose owners may register a decision listener through `ExternalDataConsent.registerDecisionListener`; registration returns a closeable for plugin shutdown. Callbacks run after the versioned decision is stored and can refresh connected external snapshots.

OZ Map registers a world-local erasure handler. If its exploration directory remains after removal, restore the provider before erasing a player.

Player self-erasure is reserved for an explicitly configured Development test character. It is disabled by default.

`/ozt open` displays a centered shortcut grid. The **Shortcuts above inventory** player setting defaults to **As needed**. Choose **Always** to keep shortcuts above the inventory. By default, up to 14 inventory shortcuts appear centered below the inventory if they fit in one row above the hotbar. Larger groups and rows that need more space start above the inventory and wrap upward from the left. Labels count toward the required space. Inventory and quick menu labels omit OZ prefixes. Hover for the full plugin name and action. A vertical scroll area keeps tall groups accessible. The game API exposes no native inventory rectangle or UI scale, so placement uses the proportions measured in the UI debugger.
Players can choose x1, x2, or x3 button size for the dedicated `/ozt open` grid in Tools player settings. The inventory shortcut grid keeps its existing size.
Shortcut labels default to off. Saved choices take precedence, and both layouts show tooltips.
Players can hide the entire inventory shortcut grid in Tools player settings; `/ozt open` remains available.
On plugin reload, Tools closes attached shortcut panels and the inventory before rebuilding the grid. Opening `/ozt open` closes inventory shortcuts; opening the inventory closes an open quick menu. The language selector appears last in the Tools player settings.
Tools closes connected players' active UI windows before its plugin reload commands and when Tools is disabled.

`OZTools.installPluginUpdate` requires admin permissions when a player is supplied. Server-side plugins can continue to call it with a null player.

This plugin has a set of utilities and libs used by different Plugins.

The admin settings panel renders selection settings, including log levels, in a compact button grid.

- The Plugin Manager (`/ozt config`) shows the [OZ catalog](src/main/resources/plugin-catalog.json) in dependency-oriented display order. **Others** includes installed non-OZ plugins and entries offered by the external catalog. Each player can choose 5, 10, or 15 plugins per page under Tools Player Settings. The default is 15.
- Administrators can check, install, update, reinstall, and uninstall supported plugins. **Refresh catalog** reloads the catalog so new entries become visible. **Check for updates** queries plugin releases. Public external GitHub repositories are enabled. The former `allowExternalPluginRepositories` setting has been retired and old values are ignored. The named external catalog validates each package against the expected plugin identity and version. Uninstallation moves the complete plugin directory to `Plugins/.oz-uninstalled/` for recovery.
- The **Plugin Settings** tab supports multiline TEXT values through 16384 UTF-16 units, including markup. **Edit** checks that the game returned the full stored value before enabling input. Values above the limit can be edited in the settings file.
- Server administrators can customize shared UI colors and backgrounds with [UI themes](docs/ui-themes.md). Reopen the UI after selecting a theme.
- Administrators can enable **Show Inspector** under Tools Player Settings. Drag an inventory item onto the inspector and select **Inspect**. The item returns to its inventory slot, and the separate result window shows public item properties and copyable diagnostics. Closing the inventory clears the selection.

## Core Features

- Plugin Translation (i18n)
- Logger for console output
- Plugin-Change-Watcher for watching file changes in the Plugin folder
- Standard colors
- State-driven advanced UI buttons with stable hover behavior
- WebSocket Client
- SQLite DB Initializer (per Plugin)
- Player database lookup helper for recently seen players, persisted exact-name lookup, and best-effort player records
- Opt-in JVM thread lifecycle diagnostics and reusable diagnostic thread factory
- Reflection-only Mail bridge API v3 for text mail, active subject limits, mailbox capacity, and trusted plugin attachments
- Optional reflection-only FactionBridge for faction roles, accounts and total capacity licenses
- Opt-in public GitHub release checks for installed plugins, restricted by
  default to the maintained
  [`plugin-catalog.json`](src/main/resources/plugin-catalog.json). OZ Tools
  refreshes that catalogue from this repository before update checks, so new
  trusted plugins do not require a Tools release. Administrators can manually
  check, install, update, reinstall, and uninstall catalogue plugins from the
  settings overlay. Reinstallation uses the current release package while
  retaining settings and persisted data. Uninstallation moves the whole plugin
  directory, including data, to `Plugins/.oz-uninstalled/` for manual recovery
  before reloading plugins. The plugin list scrolls independently of the
  update and close actions when many plugins are installed.
  The overlay also lists installed external plugins with their declared version.
  They show only an informational tab; release notes are available when their
  `plugin.yml` `website` is a valid GitHub release URL. External update checks
  installation, reinstallation, and uninstallation remain opt-in through the
  external-repositories setting.
  On Windows servers, updates of installed plugins are disabled by default and
  show a native warning before downloading or changing files, including batch
  updates. Set `allowWindowsUpdate=true` deliberately to use an in-place
  replacement with a file backup and rollback: some plugins permit replacement
  while running, but locked files can still make an individual update fail.
  New plugin installations, update checks and release notes remain available.
  Release checks run serially with a configurable three-second request interval
  to avoid GitHub API rate limits. When GitHub reports that its API limit is
  exhausted, Tools retains the last successful release details and makes no
  further GitHub API requests until GitHub's reported reset time. Operators may
  optionally set `githubToken` in the local JSON settings file; it is sent as a
  Bearer token only to GitHub and is intentionally not shown in the game UI.

### Protect local plugin directories

Place an empty `.ozkeep` file inside a plugin subdirectory before updating. This works for OZ and third-party packages. Authors can ship markers, and administrators can add them locally. Initial installation extracts the complete package. On later updates or reinstalls the existing marked tree, including the marker, stays intact even if omitted from the release. New or changed assets inside it will **not** arrive automatically. Remove the marker before updating to resume normal package handling. The full ZIP is still downloaded. Explicit uninstall moves the whole plugin, including marked data.

A marker at the plugin root blocks updates. Updates reject symbolic links outside skipped trees. The standard swap moves protected directories without copying their contents. Windows in-place updates skip them during backup, copying and rollback. If rollback fails, check the logged staging path for recovery data before retrying.

## External libs

All librarys that were added to this plugin can be used for all plugins without shipping them included to the plugin.

- JDA 6.4.2 (without voice/Opus/JNA natives)
- GSON
- nv-websocket-client
- log4j-api
- log4j-core
- log4j-slf4j2-impl
- httpclient5

When upgrading from a JavaCord-based release, replace the complete
`Plugins/OZTools/lib` directory and restart the server process. Copying files
without deleting old jars can leave Kotlin 1.x or JavaCord dependencies in the
shared plugin classloader and prevent JDA from starting.

## Installation

Just extract the plugin into your `Plugins` folder. The jar path should look like `Plugins/OZTools/OZTools.jar`

```css
    ── RisingWorld
        ├── Plugins
        │    ├── OZTools
        │    │    ├── i18n
        │    │    │    ├── de.json
        │    │    │    ├── en.json
        │    │    │    :
        │    │    ├── lib
        │    │    │    ├── *.jar
        │    │    │    :
        │    │    ├── HISTORY.md
        │    │    ├── OZTools.jar
        │    │    ├── README.md
        │    │    ├── settings.default.json
        │    │    └── settings.<world>.json
        :    :
```

## Feature details/examples

## Thread diagnostics

Set `threadDiagnosticsEnabled=true` in the Tools `settings.<world>.json` to log
new and disappeared JVM threads every five seconds and grouped summaries every
minute through `OZ.ThreadDiagnostics`. The setting is disabled by default.

Plugins can use `DiagnosticThreadFactory` for owned workers that should log
their owner, purpose, creation, start, and end lifecycle.

## Plugin translation (i18n)

This feature can be used to translate your plugin based on the current user's configured language. Players can choose their system language, Rising World's game language, or a custom language code in the OZ Tools settings.

### Integration

```java
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.OZTools;

public class NewPlugin extends Plugin{

    // Init
    private static I18n t = null;
    @Override
    public void onEnable() {
        t = t != null ? t : new I18n(this);
    }

    // Usage example
    @EventMethod
    public void onPlayerSpawn(PlayerSpawnEvent event) {
        if (s.sendPluginWelcome) {
            Player player = event.getPlayer();
            String lang = OZTools.getPlayerLanguage(player);
            player.sendTextMessage(t.get("TC_MSG_PLUGIN_WELCOME", lang)
                    .replace("PH_PLUGIN_NAME", getDescription("name"))
                    .replace("PH_PLUGIN_VERSION", getDescription("version")));
        }
    }
}
```

Use `OZTools.getPlayerLanguage(player)` whenever a plugin needs the language code directly. `I18n#get(key, player)` resolves the same preference automatically.

### Translation files

```bash
_/Plugins/YourPluigin/i18n/en.json
_/Plugins/YourPluigin/i18n/de.json
_/Plugins/YourPluigin/i18n/__anyotherlanguage__.json

```

### Example File content

```json
{
  "tc": {
    "msg": {
      "plugin": {
        "welcome": "ℹ️ PH_PLUGIN_NAME | vPH_PLUGIN_VERSION | /PH_PLUGIN_CMD | loaded!"
      }
    }
  }
}
```

## Logger

`OZTools/settings.<world>.json` sets `logLevel` for all plugins using `OZLogger`.
The logger reads this file on first use, including when another plugin starts
before Tools.
The level applies to both Log4j output and the console fallback used when
`logInternal=true`. Changes to `logLevel` take effect when Tools reloads its
settings. Existing `logLevel` keys in individual plugin settings do not override
this central level. Direct game-server and `System.out`/`System.err` output is
outside `OZLogger` filtering.

With `logInternal=false`, Log4j writes to the console and separate plugin log
files. With `logInternal=true`, `OZLogger` writes to the game console only.

```java
import de.omegazirkel.risingworld.tools.OZLogger;
import net.risingworld.api.Plugin;

public class NewPlugin extends Plugin {

    // Init
    private static OZLogger logger() {
        return OZLogger.getInstance("NewPlugin");
    }

    // Usage example
    @Override
    public void onEnable() {
        logger().info("✅ " + this.getName() + " Plugin is enabled version:" + this.getDescription("version"));
    }
}
```

## Colors

This is just a singleton class that holds some color values. The idea behind this is to have a default set of colors for the same stuff in different plugins (and not each plugin having its own colors for errors, warnings, infos, etc.)

```java
import de.omegazirkel.risingworld.tools.Colors;

public class NewPlugin extends Plugin {

    // Init
    static final Colors c = Colors.getInstance();

    // Usage example
    @EventMethod
    public void onPlayerCommand(PlayerCommandEvent event) {
        Player player = event.getPlayer();
        player.sendTextMessage(c.okay + pluginName + ":> " + c.endTag + "Your command was successfully ignored!");
    }
}
```

## Plugin-Change-Watcher

This static helper class creates 2 new threads to watch the filesystem for changes. To use it you have to implement `FileChangeListener` int your plugin and register your plugin to start watching changes.

### Example code

```java

import de.omegazirkel.risingworld.tools.OZLogger;
import de.omegazirkel.risingworld.tools.FileChangeListener;
import de.omegazirkel.risingworld.tools.PluginChangeWatcher;

public class NewPlugin extends Plugin implements FileChangeListener{

    private static OZLogger logger() {
        return OZLogger.getInstance("NewPlugin");
    }
    static boolean flagRestart = false;

    @Override
    public void onEnable() {
        // your stuff
    }

    // Optional
    @Override
    public void onJarChanged(Path file) {
        logger().debug("Jar file changed: "+file.toString())
    }

    // Optional
    @Override
    public void onSettingsChanged(Path file) {
        logger().debug("settings.<world>.json changed: "+file.toString())
        // this.initSettings();
    }

    // Optional
    @Override
    public void onOtherFileChanged(Path file) {
        logger().debug("File changed: "+file.toString())
        // react as you like
    }

}

```

## SQLite helper

Use `SQLiteConnectionFactory.open(plugin)` for world-scoped plugin SQLite access.
The old `tools.db.SQLite` wrapper has been removed; plugin code should keep ownership
of its domain schema and pass the shared `Connection` into `PlayerSettings` or
plugin-local stores as needed.
For reads of the game-owned `Player.db`, use
`ReadOnlyWorldDatabase.open(worldDatabase.getPath())`. The SQLite fallback in
`PlayerDatabaseHelper` uses this connection so a reader cannot checkpoint or
remove the native player's WAL file.

## WebSocket

`WSClientEndpoint` invokes `WebSocketHandler` callbacks on WebSocket-owned
threads. Handlers may parse messages and perform transport work there, but must
dispatch through `ServerThreadDispatcher` before accessing Rising World API
objects or static game APIs. Do not retain `Player`, `Area`, world, inventory,
or UI objects in asynchronous callbacks.

`ServerThreadDispatcher` executes immediately on the server thread or delegates
to PluginAPI `enqueue(...)` from foreign threads. It owns no additional queue,
rejects new and already-enqueued work after `close()`, and isolates task and
enqueue exceptions. Callback producers should pass immutable values or stable
identifiers instead of Rising World API objects.

### Manager game connector

Tools opens its private Manager connector through the configured
`web.wsTargetUrl` only while `web.useWebsockets=true`. The default endpoint is `wss://rw-manager.omega-zirkel.de/ws` and the public Manager URL is `https://rw-manager.omega-zirkel.de/`; credentials are
not written to `settings.*.json` or exposed in the settings UI. On first start,
Tools creates a private random local key beside its encrypted credential; no
container or server environment variable is required. An optional
`OZ_TOOLS_GAME_CONNECTOR_CREDENTIAL_KEY` of at least 32 characters overrides
that generated key for deployments that manage their own secrets. When
upgrading from an environment-key deployment, retain that environment variable
until the existing connector credential has been reset and paired again;
otherwise Tools deliberately refuses to replace its encryption key. Automatic
provisioning identifies a server only through the trusted
proxy's observed peer IP plus the runtime game port. Set
`web.useWebsockets=true` only after the backend connector is available; this
enables the connection and feature negotiation. Turning it off closes all
Tools-managed WebSocket sessions, including those used by other OZ plugins.
When the backend detects a rejected protected native-route credential on an
authenticated connector session, Tools accepts its `connector.reset` command,
deletes the private credential, and reconnects to provision a replacement.

Consumers declare their supported event names without opening a second socket:

```java
AutoCloseable registration = OZTools.registerGameConnectorFeature("playerStatus");
// Close registration in the consumer lifecycle when the feature is unavailable.
```

Registration is a non-blocking no-op while Tools is not active. Payload
delivery remains deliberately unavailable until the versioned event contract is
released. Native plugin routes remain disabled by default through
`web.allowRoutes=false`. Individual route settings and the credential guard
still apply when the global switch is enabled. `web.allowUnsecureRequests`
controls only whether the credential guard may be bypassed.

## Radial Main menu

Plugins can register entries in the shared `/ozt` radial menu with
`PluginMenuManager.registerPluginMenu(...)`. Plugin-owned child radial menus
should use Tools-registered shared icons where appropriate. The shared
Info/Status radial action uses the `info-status` icon key; plugins should
not register duplicate copies of that icon.

Plan 04 shortcut visibility is player-aware and defaults to visible. Plugins can
register a predicate with `PluginShortcutVisibility.register(pluginName,
predicate)` and should use `PluginShortcutVisibility.playerSettingKey(pluginName)`
as the persisted player-setting key when they expose a hide/show shortcut
setting. The shared `/ozt` menu and inventory panel use the same visibility
decision.

Tools registers these shared icon keys by default:

- `info-status`: shared Info/Status radial-menu action icon
- `placeholder`: generic placeholder for future features without a dedicated icon
- `soon`: generic placeholder for future unavailable or planned features

## Player-Plugin-Settings

... description coming soon ...

## Inventory overlay buttons

On the game thread, call `InventorySidebar.register(player, id, order, panel)` with a unique ID and a fresh panel. The transparent inventory column sorts by order then ID (Inspector 100, Wallet 200, Merger 300). Registration persists across inventory closes. Tools attaches the sidebar only while the inventory is open and detaches it before reordering live children. The panel owns its pixel height. Call `updateStyle()` after resizing and `InventorySidebar.unregister(player, panel)` on hide or teardown. Native flex layout closes gaps. The SDK exposes the inventory layer only, so the column uses the former Wallet position plus an 8 px gap. Exact alignment with the native container depends on client scaling.

Use `new ItemSlot(width, height)` independently. `showItem(item, language)` shows a localized tooltip. Use `showItemWithTooltip(item, text)` or `showCustom(texture, label, text)` for custom text, null to disable it, and `clear()` to reset. Enable click or drop explicitly and validate events in the consumer.

Plugins can register compact inventory entrypoints with
`PluginMenuManager.registerPluginMenu(MenuItem)` or its scoped equivalent.
The inventory and `/ozt open` share the shortcut panel. Players can hide shortcut
labels in Tools player settings. The icon tooltip then shows the plugin name
and includes the registered action label when several actions from the same
plugin are visible.

## Shared indicators

When a HUD supplies an empty UIElement in the player attribute `tools.ui.zoneIndicatorHost`, Tools renders `zone-*-indicator` icons there. For a vertical stack, supply `tools.ui.zoneIndicatorColumn` instead. It takes precedence over the horizontal host. Without either host, Tools keeps zones in a separate lower-left column until the HUD attaches. Other icons stay in the shared panel.

Plugins can register lightweight HUD indicators with `SharedIndicators`. Tools
hides the shared indicator panel while the player's inventory overlay is open
and refreshes indicators again when the inventory closes.

## CursorManager

... description coming soon ...

## PluginMenuManager

You can hool your plugin into the player-plugin-settings overlay

### Example code

```java

public class YourPlugin extends Plugin{

    @Override
	public void onEnable() {
        // ... your stuff ...
		// register plugin settings
		PlayerPluginSettingsOverlay.registerPlayerPluginSettings(
                new YourPluginPlayerPluginSettings(getDescription("version")));
        // ... your stuff ...
	}
}
```

```java
import de.omegazirkel.risingworld.tools.ui.PlayerPluginSettings;

public class YourPluginPlayerPluginSettings extends PlayerPluginSettings {

    public YourPluginPlayerPluginSettings(String pluginVersion) {
        this.pluginLabel = YourPlugin.name;
        this.pluginVersion = pluginVersion;
    }

    @Override
    public BasePlayerPluginSettingsPanel createPlayerPluginSettingsUIElement(Player uiPlayer) {
        return new YourPluginPlayerPluginSettingsPanel(uiPlayer, pluginLabel);
    }

}
```

```java

import de.omegazirkel.risingworld.tools.ui.BasePlayerPluginSettingsPanel;

public class YourPluginPlayerPluginSettingsPanel extends BasePlayerPluginSettingsPanel {

    public YourPluginPlayerPluginSettingsPanel(Player uiPlayer, String pluginLabel) {
        super(uiPlayer, pluginLabel);
    }

    @Override
    protected void redrawContent() {
        flexWrapper.removeAllChilds();
        // TODO: implement actual settings content for YourPlugin
    }

}

```

Alternative implementation (shorter)

```java

import de.omegazirkel.risingworld.tools.ui.BasePlayerPluginSettingsPanel;
import de.omegazirkel.risingworld.tools.ui.PlayerPluginSettings;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIScrollView;
import net.risingworld.api.ui.UIScrollView.ScrollViewMode;

public class YourPluginPlayerPluginSettings extends PlayerPluginSettings {

    public YourPluginPlayerPluginSettings() {
        this.pluginLabel = YourPlugin.name;
    }

    @Override
    public BasePlayerPluginSettingsPanel createPlayerPluginSettingsUIElement(Player uiPlayer) {
        return new BasePlayerPluginSettingsPanel(uiPlayer, pluginLabel) {
            @Override
            protected void redrawContent() {
                flexWrapper.removeAllChilds();
                // TODO: implement actual settings content for YourPlugin
            }

        };
    }

}


```

### Admin PluginSettings tab

Plugins can register admin-only `settings.<world>.json` metadata for the shared
`PluginSettings` tab. Tools renders the tab only for admins and only for plugins
that register metadata. Sensitive settings must be omitted or marked sensitive;
editable values are limited to booleans, integers, and strings.

```java
import de.omegazirkel.risingworld.tools.settings.AdminSettingsEntry;
import de.omegazirkel.risingworld.tools.settings.AdminSettingsType;
import de.omegazirkel.risingworld.tools.settings.PlayerPluginAdminSettings;
import de.omegazirkel.risingworld.tools.settings.SettingsFileEditor;
import de.omegazirkel.risingworld.tools.ui.PlayerPluginSettingsOverlay;

// inside onEnable(), after settings have been initialized
PlayerPluginSettingsOverlay.registerPlayerPluginAdminSettings(
        new PlayerPluginAdminSettings(
                YourPlugin.name,
                getDescription("version"),
                () -> List.of(new AdminSettingsEntry(
                        "enableFeature",
                        "Enable feature",
                        "Turns the feature on or off.",
                        String.valueOf(settings.enableFeature),
                        "false",
                        AdminSettingsType.BOOLEAN,
                        false,
                        value -> SettingsFileEditor.writeValue(settingsPath, "enableFeature", value))),
                () -> settings.initSettings()));
```

Use `AdminSettingsEntry.group(...)` to add labeled separators between related
settings. Group labels and descriptions use the same generated i18n lookup as
regular entries: `TC_SETTING_<KEY>_LABEL` and `TC_SETTING_<KEY>_DESC`.

```java
() -> List.of(
        AdminSettingsEntry.group("general", "General Settings"),
        new AdminSettingsEntry(
                "enableFeature",
                "Enable feature",
                "Turns the feature on or off.",
                String.valueOf(settings.enableFeature),
                "false",
                AdminSettingsType.BOOLEAN,
                false,
                value -> SettingsFileEditor.writeValue(settingsPath, "enableFeature", value)));
```

### Shared UI integration rules

Feature plugins should register shared UI hooks during `onEnable()` after their
settings and assets have been initialized. Unregister plugin-owned hooks during
`onDisable()` when the API provides an unregister method. Keep registration
content plugin-specific; reusable UI infrastructure belongs in Tools.

#### Inventory overlay buttons

Use `InventoryOverlayButtons` for compact actions shown below the player
inventory. Tools sorts registered buttons by plugin name and label, so plugins
must use stable labels and stable plugin names.

```java
import de.omegazirkel.risingworld.tools.ui.InventoryOverlayButtons;

InventoryOverlayButtons.registerButton(
        YourPlugin.name,
        "Open",
        "your-plugin-icon",
        event -> openPluginUi(event.getPlayer()));

// onDisable()
InventoryOverlayButtons.unregisterButtons(YourPlugin.name);
```

Rules:

- `pluginName` and `label` must not be blank.
- `iconKey` is optional; when supplied, the icon must be loaded through
  `AssetManager`.
- Button callbacks must stay lightweight and should open plugin-owned UI or
  delegate to plugin-owned services.

#### Shared indicators

When a HUD supplies an empty UIElement in the player attribute `tools.ui.zoneIndicatorHost`, Tools renders `zone-*-indicator` icons there. For a vertical stack, supply `tools.ui.zoneIndicatorColumn` instead. It takes precedence over the horizontal host. Removing both attributes restores the shared panel on refresh. Other icons stay in the shared panel.

Use `SharedIndicators` for small HUD indicators that are visible only when a
provider says they should be visible. Tools refreshes indicators on player
connect/spawn and when providers are registered or unregistered.

```java
import de.omegazirkel.risingworld.tools.ui.SharedIndicatorProvider;
import de.omegazirkel.risingworld.tools.ui.SharedIndicators;

SharedIndicators.registerProvider(YourPlugin.name, new SharedIndicatorProvider() {
    @Override
    public boolean showIndicator(Player player) {
        return isPlayerInPluginArea(player);
    }

    @Override
    public String getIcon(Player player) {
        return "your-plugin-icon";
    }
});

// onDisable()
SharedIndicators.unregisterProvider(YourPlugin.name);
```

Rules:

- Providers must not throw; Tools catches provider failures and hides the
  failing indicator.
- `getIcon(Player)` returns an `AssetManager` icon key, not a file path.
- Indicators are sorted deterministically by plugin name and icon key.

#### Dynamic tab overlays

Use `BasePluginOverlayWithTabs` for plugin overlays with tabs. New overlays
should prefer `setupTabContainer()` and `addTab(...)` instead of manual X
offsets. Add only currently available tabs; hidden tabs should simply not be
registered for that rebuild.

```java
public class YourOverlay extends BasePluginOverlayWithTabs {
    private PluginTab active = PluginTab.OVERVIEW;

    @Override
    protected void setupTabs() {
        setupTabContainer();
        addTab("Overview", 150, active == PluginTab.OVERVIEW,
                () -> switchTab(PluginTab.OVERVIEW));
        if (canShowAdminTab(uiPlayer)) {
            addTab("Admin", 150, active == PluginTab.ADMIN, true,
                    () -> switchTab(PluginTab.ADMIN));
        }
        setupActiveTabContent();
    }
}
```

Rules:

- Validate the active tab before rebuilding; if the active tab became hidden,
  switch to a visible default tab.
- Put tab-specific content in the overlay body, not in the tab container.
- Existing overlays can still use the older `tab(text, x, y, width, action)`
  helper until they migrate.

#### Plugin Info/Status providers

Use `PluginInfoStatusProviders` to expose plugin-specific RichText strings for
the shared Info/Status panel. Register one provider per plugin and wire plugin
buttons, menu entries, or commands to `PluginInfoStatusProviders.show(...)`.

```java
import de.omegazirkel.risingworld.tools.ui.PluginInfoStatusProvider;
import de.omegazirkel.risingworld.tools.ui.PluginInfoStatusProviders;

PluginInfoStatusProviders.registerProvider(new PluginInfoStatusProvider() {
    @Override
    public String getPluginName() {
        return YourPlugin.name;
    }

    @Override
    public String getInfo(Player player) {
        return "<b>Your Plugin</b>\nShort player-facing description.";
    }

    @Override
    public String getStatus(Player player) {
        return "Enabled: true";
    }
});

PluginInfoStatusProviders.show(player, YourPlugin.name);

// onDisable()
PluginInfoStatusProviders.unregisterProvider(YourPlugin.name);
```

Rules:

- `getInfo(Player)` and `getStatus(Player)` return RichText strings only.
- Return `""` or `null` for empty content; Tools renders both safely.
- Provider failures are caught by Tools and rendered as empty/error-safe panel
  content.

## AssetManager

... description coming soon ...

## Contributor Workflow

- Review `AGENTS.md`, `PLANS.md`, `.codex/agents.toml`, and `.codex/skills/` before making structural changes.
- Verify Rising World API usage with `scripts/verify-plugin-api.sh` when adding or changing API calls.
- Run `mvn -B -DskipTests package` and `mvn -B test` before release-facing changes are merged.
- Use `RUNTIME_TESTING.md` and `scripts/docker-runtime-smoke.sh <PluginFolderName>` for runtime smoke tests when behavior changes need server validation.
- Keep `README.md` and `HISTORY.md` current and use Conventional Commit titles for commits and PRs.

## Optional event reporting

Producers can expose default-on world switches through `EventLogSettings`. Use one key per event type and call its publication method before constructing the event. The settings editor persists the choice in the producer’s world file.

Use `EventBridge.publish(() -> AuditEvent.create(player, message, code, pluginId, channel))` for structured reporting. Pass a null player for a system occurrence. The bridge captures only the local database ID and character name. A missing or blank channel becomes `default`. Use `EventMessage.localized(catalog, key, arguments)` with the producer's initialized i18n catalog and literal placeholder replacements. Use `EventMessage.literal(text)` for user-authored text.

The optional provider registers an enqueue-only callback and closes its registration on disable. Publication is best effort and a successful handoff does not acknowledge persistence. `DiscordBridge` remains available for independent Discord integrations.

The existing GameConnector accepts `ozEvent` only when the negotiated reply explicitly includes `ozEventsLive: true`. The optional Events erasure step is required for new requests while the provider is installed or its standard world database is present. The shared coordinator journals each request's step list so a temporary disappearance is retried.

## JSON-only distribution

Settings defaults (`settings.default.json`) and translations (`i18n/*.json`)
are shipped only as JSON. Legacy default and translation `.properties` files
are no longer included. Runtime settings remain world-scoped as
`settings.<world>.json`; migration of an existing `settings.properties` and
its backup remains supported. Updating the package does not delete old files
already present on the server. Use `mvn clean package` for a fresh local
package; ZIP assembly also excludes stale legacy settings and translations.

## Maintenance

Cached SQLite stores flush during shutdown. Scoped menu and settings registration, update UI dispatch and permission template copying are available in Tools.
Scoped settings, data and admin panels are removed on the server thread when the displayed registration ends or is replaced.

Server Gallery has its own permission for public screenshots, text, capture time and coordinates. A pending or declined decision keeps captures local. Erasure requires the gallery provider when its world database is present.

With Advanced Chat 0.4.1, Manager consent covers verified web chat access. Advanced Chat consent covers in-game participation and sharing group and language. Advanced Chat uses an independent consent purpose and requires explicit Manager protocol confirmation. Discord and Advanced Chat decisions remain manageable when their connection is unavailable.

### Optional chat routing and colors

Use `AdvancedChatBridge.register` on enable and `unregister(this)` on disable.
Providers keep their transports and supply a live recipient predicate. Advanced
Chat installs the renderer and prefix overrides. Registration alone does not
transfer native event ownership. Check `skipNative` and use `sendToChannel`
for game-side delivery. Never retry a callback that may already have delivered.
The longest reserved prefix wins even during a provider outage. Unknown prefixes
produce a content-free `chat.prefix.unknown` audit event when Events is available.

`AdminSettingsType.COLOR` offers a native picker with an RGB swatch and editable
`#RGB` or `#RRGGBB` text. Save commits the selection. Only settings with an
empty default support clearing the color.

## Local map data API

OZ Map Renderer consumes the active world's native sources through
[MapDataBridge](docs/map-data-bridge.md). Admin Utils supplies the provider.

### Wallet currency selection

Use `WalletBridge.selectCurrency(player, current, allowDefault, selected, cancelled)`. A false result means no overlay opened. Only the selection callback changes the assignment. An empty selection means dynamic default. Resolve once with `resolveCurrency` before agreeing a price. Stop on null and persist the returned code for settlement and refunds. The Wallet provider protects resolved identifiers against reuse. `migrationCurrencyIdentifier()` is reserved for binding previously blank obligations. `TableScrollView.setFlushHeader()` extends the header background to the right edge.

## NPC positioning

NpcPositioningOverlay provides world-axis NPC positioning with per-player movement and rotation steps, exclusive editing, reset and cancellation. The owning plugin authorizes edits and commits the final transform.
