# Shared runtime API
<!-- codemap-id: rw-plugin-oz-tools/shared-api -->

## Responsibility

Shared runtime facade, logging, i18n, GameConnector and optional plugin bridges. Sibling plugins consume this API. OZTools exposes GameConnector event publication and closeable request handler registration. Authenticated requests dispatch to the game thread. The item, NPC and clothing export includes exact build, payload version and a category fingerprint. Verify event producers, backend consumers and consent before changing contracts.

## Source and tests

- [PluginUpdateFiles](../../src/de/omegazirkel/risingworld/tools/PluginUpdateFiles.java) skips installed `.ozkeep` trees during extraction and preserves them across swaps. [Updater tests](../../src-test/de/omegazirkel/risingworld/tools/PluginUpdateFilesTest.java) cover rollback and in-place updates.

- [Plugin update actions](../../src/de/omegazirkel/risingworld/tools/ui/PluginUpdateActions.java) check permissions for player-scoped updates and dispatch player callbacks. [Area permission templates](../../src/de/omegazirkel/risingworld/tools/utils/AreaPermissionTemplates.java) copy feature-owned packaged area permissions.

- [`OZTools`](../../src/de/omegazirkel/risingworld/OZTools.java)
- [`OZToolsRuntime`](../../src/de/omegazirkel/risingworld/OZToolsRuntime.java)
- [`GameConnectorService`](../../src/de/omegazirkel/risingworld/tools/GameConnectorService.java)
- [GameConnector request dispatch](../../src/de/omegazirkel/risingworld/tools/GameConnectorRequests.java) and [native definition export](../../src/de/omegazirkel/risingworld/tools/GameDefinitionExport.java)
- [EventBridge](../../src/de/omegazirkel/risingworld/tools/bridge/EventBridge.java) hands structured audit events to the optional OZ Events provider. [DiscordBridge](../../src/de/omegazirkel/risingworld/tools/bridge/DiscordBridge.java) remains independently available.
- [EventLogSettings](../../src/de/omegazirkel/risingworld/tools/settings/EventLogSettings.java) exposes producer-owned event switches and gates callbacks before event construction. [Regression test](../../src-test/de/omegazirkel/risingworld/tools/EventLogSettingsTest.java)
- [Optional bridges](../../src/de/omegazirkel/risingworld/tools/bridge/) wrap discovery and calls for Wallet, Mail and Factions; the target plugins own their contracts.
- [`OZLogger`](../../src/de/omegazirkel/risingworld/tools/OZLogger.java)
- [`I18n`](../../src/de/omegazirkel/risingworld/tools/I18n.java)
- [`GameConnectorServiceTest`](../../src-test/de/omegazirkel/risingworld/tools/GameConnectorServiceTest.java)

See the [repository index](../README.md) for lifecycle, build and cross-repository dependencies.
