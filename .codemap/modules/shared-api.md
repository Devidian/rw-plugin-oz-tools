# Shared runtime API
<!-- codemap-id: rw-plugin-oz-tools/shared-api -->

## Responsibility

Shared runtime facade, logging, i18n, GameConnector and optional plugin bridges. Sibling plugins consume this API. OZTools exposes GameConnector event publication and closeable request handler registration. Authenticated requests dispatch to the game thread. The item, NPC and clothing export includes exact build, payload version and a category fingerprint. Verify event producers, backend consumers and consent before changing contracts.

## Source and tests
- [MapDataBridge](../../src/de/omegazirkel/risingworld/tools/bridge/MapDataBridge.java) provides a single worker-side session for the active world. See the [map data contract](../../docs/map-data-bridge.md) and [lifecycle tests](../../src-test/de/omegazirkel/risingworld/tools/bridge/MapDataBridgeTest.java).

- [MapLayers](../../src/de/omegazirkel/risingworld/tools/bridge/MapLayers.java) owns optional viewer-specific layer descriptors, identity-scoped registrations and invalidation. [Tests](../../src-test/de/omegazirkel/risingworld/tools/bridge/MapLayersTest.java) and [provider guide](../../docs/map-layers.md).

- [AdvancedChatBridge](../../src/de/omegazirkel/risingworld/tools/bridge/AdvancedChatBridge.java) coordinates optional routing and lifetime by plugin instance. [Tests](../../src-test/de/omegazirkel/risingworld/tools/bridge/AdvancedChatBridgeTest.java) cover conflict, removal and invalid prefix handling.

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

Advanced Chat uses the [explicit connector readiness check](../../src/de/omegazirkel/risingworld/tools/GameConnectorService.java) and the [independent consent purpose](../../src/de/omegazirkel/risingworld/tools/ExternalDataConsent.java).

For game-origin messages, `AdvancedChatBridge.sendFromPlayer` supplies the live sender for synchronous language and group formatting. External senders use `sendToChannel`.

[Colors.chatLine](../../src/de/omegazirkel/risingworld/tools/Colors.java) colors the header through the colon and renders a white body for game chat. [Regression tests](../../src-test/de/omegazirkel/risingworld/tools/ColorsTest.java) cover inline colors and additional colons.

OZ Map registers the world-local map step. The erasure service requires this step while the plugin or exploration directory exists.

Server Gallery uses the independent GALLERY consent purpose and registers a world-local erasure handler with [PlayerErasureService](../../src/de/omegazirkel/risingworld/tools/privacy/PlayerErasureService.java).
The [native access facade](../../src/de/omegazirkel/risingworld/OZToolsNativeWebAccess.java) provides authorizeManager for routes that always require a paired credential.

[MapTileBridge](../../src/de/omegazirkel/risingworld/tools/bridge/MapTileBridge.java) binds reads to a provider generation. [MapSetupBridge](../../src/de/omegazirkel/risingworld/tools/bridge/MapSetupBridge.java) dispatches typed actions after an admin check. Its publishSample method accepts strings so relocated renderer Gson classes stay out of the Tools API. [Tests](../../src-test/de/omegazirkel/risingworld/tools/bridge/MapIntegrationTest.java) cover replacement and teardown.

[GameConnectorService](../../src/de/omegazirkel/risingworld/tools/GameConnectorService.java) requires explicit nativeMapVersion 1 negotiation. Separate setup actions enable global routes or sockets after administrator confirmation.

[WalletBridge](../../src/de/omegazirkel/risingworld/tools/bridge/WalletBridge.java) delegates currency selection, resolution and migration lookup to Wallet. [Missing-provider checks](../../src-test/de/omegazirkel/risingworld/tools/bridge/WalletBridgeTest.java) protect the optional boundary. [TableScrollView](../../src/de/omegazirkel/risingworld/tools/ui/table/TableScrollView.java) supports an opt-in flush header.

Document transfers opt in via `OZTools.registerGameConnectorDocumentRequest`. Both peers must support the 4 MiB limit.

WalletBridge.commerceBalances forwards the viewer, overlay panel, relevant currency codes and optional account to Wallet. It returns no view when the provider is unavailable.
