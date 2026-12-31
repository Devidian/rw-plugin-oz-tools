# Changelog

## Unreleased

## [0.47.0] - 2026-12-31

Merchants and market criers now share a positioning editor. Preview each move and rotation, reset the NPC or save its new location. Your step sizes are remembered even if you cancel. Install OZ Tools first.

## [0.46.0] - 2026-12-31

- WalletBridge.commerceBalances forwards the viewer, overlay panel, relevant currency codes and optional account to Wallet. It returns no view when the provider is unavailable.

- Allow explicitly registered GameConnector document handlers to transfer up to 4 MiB.

## [0.45.0] - 2026-12-26

- Add optional Wallet currency selection and resolution, and a flush table header option.

## [0.44.0] - 2026-12-26

- Add scoped map setup and read-only worker tile contracts.
- Support confirmed server-wide web settings and versioned Manager map status.

## [0.43.0] - 2026-12-25

- List OZ Map Renderer in the plugin manager.

- Add the in-process map data bridge for the optional local renderer.

## [0.42.0] - 2026-12-22

Install OZ Map from the plugin manager. Administrators can enable or disable each registered map layer in the settings of the plugin that provides it. All layers are available by default and respect viewer permissions.

Player erasure includes saved exploration. Temporary rsync directories no longer interrupt plugin monitoring. Install Tools before updating map providers.

Requires Rising World 0.9.4.5.

## [0.41.0] - 2026-12-20

- Add separate Server Gallery consent, player erasure integration and authenticated Manager routes. Include Server Gallery in the installer catalog.

## [0.40.0] - 2026-12-19

- Reopen Plugin Manager safely after a reload and compare cached releases with loaded plugin versions.
- Replace OZ Tools lib/*.jar dependencies as a set during updates to prevent mixed versions.
- Center the lower inventory shortcuts and add an option to always show them above the inventory.

## [0.39.0] - 2026-12-19

- Attach the shared inventory sidebar only while inventory is open and detach it before reordering panels to prevent duplicate Wallet displays.
- Zone icons stay at the lower left while the Land Claim HUD loads or reloads.
- Shortcut labels omit OZ prefixes and shorten the admin approvals action. Tooltips retain the full names.
- Inventory shortcuts wrap above the inventory instead of beside chat. Plugin Manager tabs now share a content area bounded by the navigation and panel bottom.
- Added InventorySidebar and ItemSlot. The Inspector uses both and keeps its native handle checks.

## [0.38.2] - 2026-12-19

- Zone icons now stack to the left of the Land Claim HUD with Land Claim 0.26.1. Older HUDs keep the horizontal layout.
- Requires Rising World 0.9.4.5. Update Tools before Land Claim.

## [0.38.1] - 2026-12-18

- The privacy menu now explains which permission covers Manager web chat and which covers in-game participation and profile details.
- Updated shared libraries address security vulnerabilities. Existing settings are preserved.
- Requires Rising World 0.9.4.5. Install Tools before updating Advanced Chat and Global Intercom.
- Updated HttpClient to 5.7, HttpCore to 5.5.1, Jackson BOM to 2.23.1 and Log4j to 2.26.1.

## [0.38.0] - 2026-12-18

- Zone icons now appear in the compact Land Claim HUD when available. Other notifications keep their usual position.
- Opening the inventory hides the indicators even when inventory shortcuts are disabled.
- Requires Rising World 0.9.4.5. Install Tools before Land Claim 0.26.0.

## [0.37.0] - 2026-12-18

- Batch updates verify and install Tools first. If that fails, the remaining plugins stay untouched. The installer remembers its catalog across restarts and lists Inventory Utils. Color selection, button styling and area boundaries have been corrected.
- Install Tools before updating dependent plugins. Reload once after successful staging. Existing player preferences remain in place.
- Requires Rising World 0.9.4.5.

## [0.36.1] - 2026-12-14

- Connect directly to `wss://rw-manager.omega-zirkel.de/ws` by default so an outage of the legacy proxy no longer interrupts new connections using the default settings.
- Default Manager links now open `https://rw-manager.omega-zirkel.de/`.
- Existing world settings are preserved. To switch an existing world, update web.wsTargetUrl and web.publicManagerUrl in its settings file.

## [0.36.0] - 2026-12-13

- Add optional Advanced Chat channel registration, live sender formatting and cleanup on unload.
- Add native RGB picker previews and a white chat message body.

## [0.35.0] - 2026-12-13

- Protect installed plugin subdirectories from updates with an empty `.ozkeep` file. This also applies to external plugins. Protected assets no longer update automatically.
- Hide shortcut labels by default while retaining saved choices. Tooltips work with either layout.

## [0.34.0] - 2026-12-11

- Browse a paginated plugin catalog and choose separate catalog refresh and release checks.
- Edit long multiline Plugin Settings safely, including Rich Text. Keep the existing saved text when the game cannot return it in full.
- Customize supported OZ plugin surfaces with server-wide themes and enable the read-only administrator item inspector in inventory.
- Install compatible external catalog plugins through administrator controls. The former external repository setting has been retired.
- Add OZ Advanced Chat to the in-game installer catalog.

## [0.33.0] - 2026-12-10

- Add Advanced Chat consent and authenticated feature readiness. Preserve Discord consent access during connection outages.

## [0.32.0] - 2026-12-05 | Manager definition catalogs

- Register authenticated, versioned Manager requests and dispatch them on the game server thread.
- Export native item, NPC and clothing catalogs with localized names and a fingerprint for each category.

## [0.31.3] - 2026-12-04 | Localized UI tooltips

- Show German and English tooltips on icon-only inventory and quick-menu shortcuts and on tab-page arrows.
- Show a localized close tooltip on shared plugin overlays, Info/Status and player settings.
- Place button tooltips on the interactive surface.

## [0.31.2] - 2026-12-01 | Rising World 0.9.4

- Update the bundled Rising World PluginAPI and build configuration to 0.9.4.

## [0.31.1] - 2026-11-29 | Player settings and shortcut reloads

- Show the language selector last in the player settings so all options remain visible when expanded.
- Serialize inventory shortcut panel changes and retire pending UI work when Tools shuts down.
- List OZ Events in the in-game plugin installer.

## [0.31.0] - 2026-11-28 | Structured event reporting

- Add optional structured event reporting, explicit Manager live event negotiation, and OZ Events participation in player erasure.
- Provide producer-owned, default-on event logging switches through the shared admin settings.
- Add a paged overlay tab bar and wait for GameConnector authentication before negotiating capabilities.

## [0.30.0] - 2026-11-27 | Reliable reload and shared registrations

- Cached SQLite stores flush during shutdown. Scoped menu and settings registration, update UI dispatch and permission template copying are available in Tools.
- Remove displayed settings, data and admin panels when their scoped provider registration ends or is replaced.
- Require admin permissions for player-scoped plugin installation and updates at the API entry point.

## [0.29.1] - 2026-11-19 | Privacy shortcut

- Add a dedicated privacy overlay with one tab per active external data purpose. Open it from the plugin shortcut menu or with `/ozt privacy`. Login notices now point to the privacy command.
- Clarify that the in-game Discord chat permission requires neither a Discord account nor server membership.

## [0.29.0] - 2026-11-18 | External data choices

- Show purpose decisions in a dedicated compact tab; explain pending and declined choices with native login dialogs, and never kick a player for declining.
- Localize the WebSocket and plugin-route admin settings and list every `/ozt` command in help.

- Notify purpose owners immediately after a player changes an external-data consent decision.

- Make the global WebSocket opt-in block connection establishment and close active OZ WebSocket sessions when disabled.
- Add a default-off global switch for OZ plugin web routes.

## [0.28.3] - 2026-10-27 | Central OZ logging level

- fix: apply the Tools log level to every OZLogger, including early plugin startup, internal console logging, and settings reloads.

## [0.28.2] - 2026-10-15 | Discord event threads

- feat: Add a reflection-only topic overload for optional Discord event threads; older Discord Connect versions fail without direct-channel fallback.

## [0.28.1] - 2026-10-13 | Reload and shortcut layout

- fix: close active player UI windows before plugin reloads so stale modal overlays do not survive a reload.
- fix: remove stale inventory shortcut panels across plugin reloads before recreating the grid.
- fix: keep the centered quick menu and inventory shortcut grid mutually exclusive when either is opened.

## [0.28.0] - 2026-10-06 | Inventory shortcut visibility

- feat: let players hide all inventory plugin shortcuts while keeping `/ozt open` available.
- build: move the plugin baseline to Java 25 and refresh the bundled PluginAPI 0.9.3.2 JAR.

## [0.27.3] - 2026-10-06 | Scaled quick menu

- fix: keep plugin navigation buttons inside the settings sidebar without a scrollbar.
- feat: save x1, x2, or x3 button size for the dedicated quick menu per player.
- fix: fit enlarged quick-menu buttons to the screen and scroll vertically only when needed.
- Add OZ - Stargate to the trusted plugin installation catalogue after its public release.

## [0.27.2] - 2026-10-02 | Settings and inventory shortcut layout

- fix: scroll the plugin list in the settings overlay while keeping the action buttons visible.
- fix: wrap overflowing inventory shortcuts inside the left inventory area, aligned with the inventory's top edge.

## [0.27.1] - 2026-10-01 | Inventory interaction fix

- fix: let inventory item slots receive pointer input beneath the transparent shortcut panel.

## [0.27.0] - 2026-09-30 | Shortcut panels and read-only player lookups

- fix: release the native modal cursor before opening the selected `/ozt open` shortcut, so directly opened plugin overlays remain visible.
- change: replace the /ozt radial entry with a centered shortcut grid and adjust inventory shortcut row capacity and overflow placement.

- fix: open fallback reads of the game-owned player database in SQLite
  read-only mode, preserving the native WAL while other plugins query players.

## [0.26.3] - 2026-09-25 | Compact admin settings choices

- change: show the available Tools log levels in a compact admin settings button grid.
- change: render every plugin admin `SELECT` setting with an adaptive button grid.

## [0.26.2] - 2026-09-24 | Reliable radial-menu actions

- fix: execute each radial-menu selection only once, preventing duplicate
  actions such as renaming or expanding a land claim.

## [0.26.1] - 2026-09-24 | Mail subject-limit bridge

- feat: expose OZ Mail's active subject-length limit through `MailBridge` so consumers can create compatible mail subjects.

## [0.26.0] - 2026-09-23 | JSON-only settings runtime

- change: stop reading, migrating, watching, and preserving legacy plugin `settings.properties` files.
- change: create missing world-scoped JSON settings from packaged defaults and warn administrators to transfer any legacy values manually.

## [0.25.0] - 2026-09-22 | Faction bridge and connector exposure

- feat: add the optional reflection-only FactionBridge for faction identity,
  roles, accounts, balances and total capacity licenses.
- feat: add OZ - Factions to the trusted in-game plugin catalogue.
- fix: do not establish the Manager connector WebSocket unless the root
  `server.properties` explicitly enables `Server_WebserverExposePlugins=true`.

## [0.24.11] - 2026-09-19 | Cleanup Wallet bridge

- feat: expose idempotent system-account credits through the optional Wallet bridge for durable plugin-owned cleanup payouts.

## [0.24.9] - 2026-09-18 | Release pipeline compatibility

- fix: install PluginAPI 0.9.3.2 in release validation and publishing workflows.

## [0.24.8] - 2026-09-18 | Corrupt settings recovery

- fix: preserve malformed world JSON settings as timestamped diagnostics and restore the packaged defaults so plugins can start again.

## [0.24.7] - 2026-09-15 | Runtime translation refresh

- fix: reload JSON translation catalogues whenever a plugin runtime is initialized, including after reloads at the same path.

## [0.24.6] - 2026-09-13 | GitHub update-check limits

- fix: honor GitHub API rate-limit reset headers across plugin release checks, retaining prior release notes while requests are blocked.
- feat: support an optional JSON-only `githubToken` for authenticated GitHub API requests.

## [0.24.5] - 2026-09-13 | Plugin reinstall and uninstall

- feat: let administrators reinstall the current trusted plugin release while retaining settings and saved data.
- feat: let administrators reversibly uninstall compatible plugins by moving their complete directory to `.oz-uninstalled` before reloading plugins.

## [0.24.4] - 2026-09-13 | Plugin-update translations

- fix: refresh packaged JSON translation catalogues during plugin updates while retaining local settings and data.

## [0.24.3] - 2026-09-11 | Plugin-setting localization

- fix: resolve dotted plugin-setting keys so translated settings and options render correctly.

## [0.24.2] - 2026-09-08 | External plugin manager and Windows update attempts

- feat: show installed external plugins and their declared versions in the shared settings overlay, with release notes only for valid GitHub release URLs.
- fix: retain world settings, JSON data, and SQLite files while refreshing package defaults during plugin updates.
- feat: add default-disabled `allowWindowsUpdate` for guarded in-place update attempts with isolated backup and rollback; locked running JARs still fail safely.

## [0.24.1] - 2026-09-07 | Connector recovery and Windows update safety

- fix: reset and reprovision the private Manager connector credential when the authenticated backend session rejects a protected native route with 401.
- fix: block automatic updates of installed plugins on Windows servers while retaining new-plugin installation, update checks, and release notes.
- build: ship JSON settings and translations only; retain existing-server migration and backups.

## [0.24.0] - 2026-09-05 | Native web security and Manager connector

- feat: provide authenticated, game-managed native web routes for compatible OZ plugins.
- feat: add the authenticated Manager WebSocket connector with player-status support.
- security: persist connector credentials separately and reject malformed connector errors without exposing payloads.
- change: migrate runtime settings and localization resources to JSON with compatibility for existing server data.

## [0.23.14] - 2026-08-10 | Mail system-report bridge

- feat: expose trusted, quota-exempt OZ Mail system-report delivery to sibling plugins.

## [0.23.13] - 2026-08-06 | Wallet audit-language bridge

- fix: expose Wallet's configured system-account audit language through the optional reflection bridge

## [0.23.12] - 2026-08-05 | Wallet system-account bridge

- feat: extend the shared optional Wallet bridge with system-account discovery, lifecycle, balances, and idempotent transfer wrappers
- fix: keep shared table headers aligned with their scroll content
- fix: localize selectable admin-setting option labels through plugin i18n

## [0.23.11] - 2026-07-27 | Mail bridge API v2

- feat: extend the optional Mail bridge to API v2 with mailbox-capacity checks and trusted attachments
- fix: preserve the API v1 text-mail request contract for existing consumers

## [0.23.10] - 2026-07-24 | Catalogue initialization fallback

- fix: prevent bundled catalogue resource failures from aborting OZ Tools class initialization during plugin reloads
- fix: resolve the bundled catalogue through the active Rising World plugin class loader and retain remote catalogue checks as a safe fallback

## [0.23.9] - 2026-07-24 | Trusted plugin catalogue

- feat: load the trusted OZ plugin catalogue from the Tools repository with a validated bundled fallback
- feat: make OZ Bosses available for installation through the plugin manager
- security: restrict default update trust to exact catalogue repositories instead of every Devidian repository

## [0.23.8] - 2026-07-24 | Shared optional bridges

- feat: provide central reflection-only Discord, Wallet, and Mail bridges for OZ plugins
- refactor: keep the plugin entry point limited to lifecycle wiring and event delegation

## [0.23.7] - 2026-07-24 | Button surface icons

- fix: allow shared advanced buttons to render action icons on their clickable surface

## [0.23.6] - 2026-07-21 | Update UI translations

- fix: translate all player-facing plugin update actions and confirmations

## [0.23.5] - 2026-07-21 | Player language preferences

- feat: let players choose system, game, or custom language codes through OZ Tools
- feat: expose `OZTools.getPlayerLanguage(player)` as the shared language resolver for OZ plugins

## [0.23.4] - 2026-07-21 | Windows plugin updates

- fix: exclude temporary update and backup directories from the plugin file watcher to avoid Windows sharing violations during plugin replacement

## [0.23.3] - 2026-07-21 | Plugin update diagnostics

- fix: preserve the original plugin-installation error when Windows cannot immediately remove the temporary staging directory

## [0.23.2] - 2026-07-21 | Batch update selection

- fix: exclude OZ catalogue plugins that are not installed from the combined update action

## [0.23.1] - 2026-07-20 | Batch update usability

- feat: install multiple pending plugin updates serially with one reload after completion
- fix: make the combined release-notes confirmation vertically scrollable and align its update action with individual updates
- fix: prevent horizontal table scrollbars caused by percent-width table content

## [0.23.0] - 2026-07-20 | Advanced buttons

- refactor: add state-driven advanced buttons with stable layout containers to
  prevent hover glitches after enable/disable transitions
- change: use the Plugin Manager button style as the shared default and retire
  blue info styling from OZ Tools UI usage

## [0.22.8] - 2026-07-20 | Decimal admin settings

- feat: allow plugins to expose validated decimal values in the in-game admin settings UI

## [0.22.7] - 2026-07-20 | Preserve local plugin files

- fix: retain local files that are not part of an update package while replacing plugin files

## [0.22.6] - 2026-07-20 | Safe Shop updates

- fix: retain JSON-based admin shop definitions and zone files during plugin updates

## [0.22.5] - 2026-07-20 | Safe plugin updates

- fix: retain each plugin's settings and SQLite player data when installing an update

## [0.22.4] - 2026-07-20 | Update management completion

- fix: refresh installed version state immediately after a successful plugin update
- fix: restore the update action and show a localized warning when an update fails
- fix: use the maintained OZ release source when installed plugin metadata is missing
- change: show persistent release notes, targeted checks, and the most recent check time

## [0.22.3] - 2026-07-20 | Plugin update management

- feat: add opt-in delayed public GitHub update checks with OZ-only default trust policy
- feat: show current and available plugin versions in the shared settings overlay
- feat: add confirmed administrator update installation with staging and rollback
- fix: follow GitHub release asset redirects and serialize release checks with a configurable delay
- fix: keep the update action disabled while installation is in progress and report failed updates to administrators
- test: cover GitHub repository parsing, version comparisons, and release ZIP selection

## [0.22.2] - 2026-07-17 | Offline player lookup

- feat: add exact persisted-player name lookup for feature plugins that must address offline players

## [0.22.1] - 2026-07-14 | Icon set and shared UI polish

- fix: resolve player-selected shortcut icons in the inventory overlay
- fix: render the icon-style selector with the same settings-card layout as the other player options
- fix: place the global icon-style selector inside the Tools settings grid
- change: rename shared menu and status icon keys to their final semantic names
- change: expose the Modern/Classic icon selector only in OZTools settings
- change: own the shared debug and tools icons in OZTools

## [0.22.0] - 2026-06-15 | JDA shared runtime

- change: replace JavaCord with JDA 6.4.2 without voice/Opus/JNA native dependencies
- change: update HttpClient to 5.6.1, Gson to 2.14.0, Log4j to 2.26.0, and JUnit to 4.13.2
- feat: route JDA SLF4J 2.0.18 logging through Log4j
- fix: pin Kotlin 2.2.21 and clear packaged runtime libraries before every package build
- change: remove unused json-simple, HttpClient Fluent, Jakarta WebSocket, and Tyrus runtime libraries
- change: retain nv-websocket-client 2.14 for Global Intercom

## [0.21.2] - 2026-06-14 | Thread lifecycle diagnostics

- feat: add opt-in JVM-wide thread lifecycle sampling and summaries
- feat: add diagnostic lifecycle logging for Tools-owned threads

## [0.21.1] - 2026-06-13 | Callback thread safety

- feat: add lifecycle-bound `ServerThreadDispatcher` for foreign callback threads
- fix: dispatch file-watcher listeners and plugin reload scheduling onto the server thread
- fix: keep asynchronous WebSocket connect work on the lifecycle-owned scheduler
- feat: verify PluginAPI Timer callback context at runtime and dispatch indicator refreshes when required
- test: cover dispatcher enqueue, immediate execution, shutdown rejection, and exception isolation
- feat: let `BasePluginOverlay` subclasses provide dynamic header and footer text

## [0.21.0] - 2026-06-08 | Shared runtime and UI controls

- feat: add player-aware shortcut visibility
- fix: make admin-settings dropdown rows reserve open-list space and add multiline text setting support
- fix: prefer the player's current stable biome sample for region detection and ignore stone overlay samples
- change: remove the ineffective Escape key close hook while Rising World HUD-layer overlays still open the native menu first
- feat: add shared select/dropdown support for plugin admin settings
- change: load i18n resources once per plugin path during enable-time initialization
- change: remove deprecated `tools.db.SQLite` after all direct consumers migrated to `SQLiteConnectionFactory`
- change: enlarge shared inventory shortcut icons and render compact labels
- feat: add player setting to hide inventory shortcut labels
- fix: keep `/ozt` menu and inventory shortcut lists mutable after player visibility filtering

## [0.20.0] - 2026-05-26 | Player settings text wrapping

- fix: let default PlayerPluginSettings labels use card-relative width and a taller wrapped text area

## [0.19.0] - 2026-05-26 | Shared UI and plugin menu support

- change: render inventory shortcut buttons from the `/ozt` main menu actions and close inventory before launching them
- feat: register shared info/status and placeholder icons for plugin menus
- feat: render shared inventory plugin buttons as icon-only controls and add a Tools info/status inventory entry
- fix: refresh already-open inventory button panels when button registrations change
- fix: hide shared zone indicators while inventory is open and restore them when it closes
- feat: register OZ.Tools info/status content for the shared plugin panel
- feat: group OZ.Tools admin PluginSettings metadata with English and German labels
- refactor: keep OZ.Tools internal logging on the single main logger path
- docs: document shared UI integration rules for feature plugins
- feat: add shared admin settings group separator entries
- feat: filter shared admin integer setting inputs to numeric characters
- feat: add shared dynamic tab container helpers for plugin overlays
- feat: sort `/ozt` main radial menu plugin entries deterministically by plugin name
- feat: add public plugin info/status provider registration and launcher contract
- fix: let `BasePluginOverlay` subclasses decide when to render so tabbed overlays can initialize their own state first
- feat: add reusable centered plugin info/status panel with i18n title, close button, tabs, and scrollable content
- feat: add shared inventory overlay indicator provider registration and compact transparent HUD panel
- feat: add shared inventory overlay button registration and transparent flex panel
- feat: add admin-only `PluginSettings` tab registration for shared settings metadata
- feat: add simple boolean/integer/string settings editor support through plugin-provided writers
- feat: expose `SettingsFileEditor` helper for comment-preserving `settings.properties` value updates
- fix: let Tools settings fallback to `settings.default.properties` values when keys are missing

## [0.18.0] - 2026-05-18 | Shared plugin data UI and lookup helpers

- fix: restore colored one-line plugin welcome message
- fix: allow shared table scroll bodies to use pixel-accurate viewport heights
- fix: prevent shared table rows from overflowing horizontally inside scroll views
- fix: keep player plugin settings navigation and headers from overlapping their layout bounds
- fix: wrap long player plugin settings labels and draw complete switch-button borders
- feat: expose best-effort player record lookups from the shared players database helper

## [0.17.1] - 2026-05-10 | PluginAPI alignment and command help fix

- build: align bundled PluginAPI jar and Maven dependency version
- fix: correct dynamic command help text and area border bounds
- docs: correct installation path example

## [0.17.0] - 2026-03-11 | Players DB helper and logger cleanup

- docs: standardize agent prompts, PR checklist, and runtime smoke-test guidance
- build: add API verification helper and stricter CI/release validation flow
- feat: add `PlayerDatabaseHelper` for shared queries against the Rising World players database
- build: package only `README.md` and `HISTORY.md` into release artifacts
- refactor: route internal OZTools subsystems through the main `OZ.Tools` logger

- fix: mirror negative Y chunk position in `AreaUtils.chunksToArea`
- refactor: added setting `logInternal` (default false)
  - will disable seperated logfiles for plugins if `true`

## [0.16.0] - 2026-02-04 | AreaUtils and removed sleep announcement

- feat: added AreaUtils class for some shared area methods (from LandClaim)
- refactor: moved sleep announcement to AdminUtils plugin

## [0.15.0] - 2026-01-27 | Refactor SQLite access

- feat: new SQLite handling implemented using cached values
  - reduces reads/writes to a minimum
- refactor: SQLite class marked as deprecated, will be removed in a future release

## [0.14.0] - 2026-01-05 | Player-Plugin-Settings Manager

- feat: new API for Plugin Settings, accessible through main radial menu

## [0.13.0] - 2025-12-28 | Refactor Consumer->Callback

[BREAKING]

- refactor: replaced Consumer with Callback (java -> rw api)

## [0.12.0] - 2025-12-24 | PlayerSettings

- feat: `PlayerSettings` database to persist player-plugin-settings [0.12.0]
- feat: small accouncement feature for players going to bed (default off) [0.11.2]
- refactor: moved onClick from `BaseButton` to `OZUIElement` [0.11.1]
- refactor: streamlined welcome message property [0.11.2]
- refactor: fix invisible line chat spam [0.11.3]
- refactor: wrong player language for bed message [0.11.4]

## [0.11.0] - 2025-12-18 | OZ UI

- feat: introduce OZ UI
  - buttons and Menu items for plugins
  - CursorManager: manages if cursor should be visible or not (when opening child-windows and closing them)
  - PluginMenuManager: main menu leads to other plugin menues
- fix,CRITICAL: create one I18n for each Plugin (translations getting overridden issue)

## [0.10.0] - 2025-12-08 | Settings & I18n refactoring

- refactor: Moved settings to PluginSettings.java (sync codebase with other plugins)
- refactor,BREAKING: I18n is now a Singleton class
- refactor: `OZLogger.setLevel` now returns `this`
- refactor: logLevel is now string and uses values (names) from log4J
  - see `settings.default.properties` for possible values (0.9.5)
- refactor: name of SQLite logger changed (0.9.5)
- refactor: dont ship `settings.properties`, renamed to `settings.default.properties` (0.9.1)
  - prevent override on plugin update
- ci: activated dependency-prs workflow (0.9.2)

## [0.9.0] - 2025-11-26 | AI-Refactoring

Note: To get this plugin up to date, i've used AI (Gemini/Chat-GPT) to help me fixing some critical issues.

- feat: GitHub Action for maven
  - needs PluginAPI in ./libs/
- refactor: Project is now a real Plugin again
- refactor: now includes all libs
- refactor: now using Log4J for OZLogger
- refactor: FileWatcher now watches globally
  - no need to implement in other plugins
- refactor: better implementation for WS handling
- fix: removed non-daemon threads preventing RW from restart/shutdown

## [0.8.1] - 2025-11-14

- refactor: changed color codes to new format

## [0.8.0] - 2025-11-13

- refactor: updated and build for unity
  - removed rwgui
  - removed assets (rwgui assets)

## [0.7.0] - 2019-12-10

- feat: `gson` maven dependency added
- feat: `javax.websocket-api` maven dependency added
- feat: `tyrus-standalone-client` maven dependency added
- feat: `WSClientEndpoint` helper class (moved from GlobalIntercom)
- feat: `SQLite.getRawDatabase` to get raw Database object
- feat: README file
- fix: check if db is not null on `SQLite`

### Changed

- [breaking] `PluginChangeWatcher` is now static with only one `WatchService` and one `WatchThread` for all `FileChangeListener` resulting in less threads opened.

## [0.6.0] - 2019-04-13

- feat: Merged Miwarre's rwgui plugin into this lib as drop-in-replacement

## [0.5.0] - 2019-04-06

- feat: Wrapper class for SQLite Database connection

## [0.4.1] - 2019-03-05

- fix: Colors class getInstance was not static

## [0.4.0] - 2019-01-31

- feat: Colors singleton class to provide streamlined colors for different plugins

## [0.3.0] - 2019-01-28

- feat: new method `getLanguageAvailable` shows all language files loaded
- refactor: the method `getLanguageUsed` now adds a hint when default language is choosen

## [0.2.0] - 2019-01-25

- feat: method to get the effective language I18n->getLanguageUsed(String language)
- HISTORY.en.md

## [0.1.1]

## [0.1.0]
