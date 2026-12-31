# PLANS.md

- [x] User accepted the positioning interface.
- [x] User accepted cursor release after closing the editor.
- [ ] Verify commerce balances with zero and large amounts, mirrored wrapping and live updates in game.

- [x] Support bounded document requests without changing ordinary connector limits.
- [ ] Verify WalletBridge currency selection and the opt-in flush table header in game.
- [ ] Add scoped map setup and read-only worker tile contracts. Verify Development reload, privacy and migration before release.

- [x] Per-provider layer switches in plugin administration. Accepted on Development.
- [x] Add the [optional map layer contract](docs/map-layers.md) and registration lifecycle tests.
- [ ] Verify map erasure with a designated test character.

- [ ] Verify Gallery consent withdrawal and erasure with a Development player.

- [x] Player accepted the Plugin Manager and shortcut changes on Development on 2026-12-19.

- [x] Development player accepted the inventory sidebar, shortcut layout and labels, Manager bounds, zone icon placement and Wallet reload fix on 2026-12-19.

- [x] Development player accepted fixed zone HUD placement and the left indicator column on 2026-12-19.

- [x] Clarify chat permissions and update the shared HTTP, Jackson and Log4j libraries.
- [x] Add inventory item inspection, server-wide themes, catalog pagination and long text editing.

- [x] Add authenticated, bounded GameConnector requests and category-specific native definition export.
- [x] Verify native item, NPC and clothing catalogs through the isolated Development Manager connector.

- [x] Add independent optional event reporting alongside the Discord bridge.
- [ ] Verify Events lifecycle, erasure and Manager capability negotiation on Development.

- [x] Enforce the player-scoped plugin install and update permission before starting any work.

- [x] Persist pending player erasure steps in SQLite and test continuation after failure and restart.
- [x] Connect the coordinator to the runtime, plugin-owned erasure steps, and the confirmed player command.
- [ ] Validate the complete erasure flow with an isolated Development player and configured relay credentials.

- [x] Separate consent tab, native login notices, German admin-setting labels and complete `/ozt` help.
- [ ] Verify the new dialog and consent layout with a player on Development.

- [x] Notify purpose owners after a persisted player decision so connected recipients can refresh immediately.
- [ ] Confirm Manager and map cache removal on Development after a live revocation and after connector reconnection.

- [ ] Validate the default-off WebSocket and plugin-route switches on Development, including a live settings toggle and consumer plugins.

- [x] Apply the Tools log level to all OZLogger output paths, including console fallback.
- [x] Validate the logging fix on Development with `logInternal=true` and `logLevel=WARN`; restore the original settings afterward.

- [ ] Validate the next-300926 change on Development with a controlled player check.
- [ ] Validate quick-menu button sizes and plugin navigation width with a player on Development.

Planning is stored in repository-local docs.

- Active implementation tasks: [docs/active/](docs/active/)
- Development validation of read-only native player queries:
  [docs/active/readonly-player-database.md](docs/active/readonly-player-database.md).
- Roadmaps and larger plans: [docs/roadmaps/](docs/roadmaps/)
- Completed phase summaries: [docs/phase-archive.md](docs/phase-archive.md)
- Planning and documentation standards: [docs/policies/repository-policy.md](docs/policies/repository-policy.md)

Every implementation plan must include objective, ownership, dependencies, risks, validation strategy, affected repositories/plugins, rollback considerations, and a markdown checkbox checklist.

Discord event thread routing is implemented locally; Development Discord validation and the separately authorized release remain open. Configuration is documented in README.md.

## Maintenance

Cached SQLite stores flush during shutdown. Scoped menu and settings registration, update UI dispatch and permission template copying are available in Tools.
Validate panel removal and replacement with connected players before adopting the scoped registration API in feature plugins.

- [x] Verify inventory hiding and embedded zone icons.

Local renderer integration uses the [MapDataBridge contract](docs/map-data-bridge.md).
