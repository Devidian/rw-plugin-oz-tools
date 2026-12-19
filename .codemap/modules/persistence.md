# SQLite persistence interfaces, caching and player settings
<!-- codemap-id: rw-plugin-oz-tools/persistence -->

## Responsibility

SQLite persistence interfaces, caching and player settings. Tools supplies reusable persistence primitives and owns shared player settings. Feature plugins own their domain databases. The cached-store shutdown flushes before retiring in-memory state. [Shutdown tests](../../src-test/de/omegazirkel/risingworld/tools/db/SQLiteCachedStoreShutdownTest.java) exercise failed-write retry.

## Source and tests

- [`SQLiteConnectionFactory`](../../src/de/omegazirkel/risingworld/tools/db/SQLiteConnectionFactory.java)
- [`SQLiteCachedStore`](../../src/de/omegazirkel/risingworld/tools/db/SQLiteCachedStore.java)
- [`DatabaseSchema`](../../src/de/omegazirkel/risingworld/tools/db/interfaces/DatabaseSchema.java)
- [`PlayerSettings`](../../src/de/omegazirkel/risingworld/tools/PlayerSettings.java)
- [`PlayerSettingsErasureTest`](../../src-test/de/omegazirkel/risingworld/tools/PlayerSettingsErasureTest.java)

See the [repository index](../README.md) for lifecycle, build and cross-repository dependencies.

[PluginUpdateStore](../../src/de/omegazirkel/risingworld/tools/PluginUpdateStore.java) stores the validated remote catalog in `plugin_catalog_cache` alongside the exact bundled document. [PluginUpdateService](../../src/de/omegazirkel/risingworld/tools/PluginUpdateService.java) revalidates it at startup and reconciles cached release status with loaded versions. Tools updates take lib/*.jar exclusively from the new package. Older builds ignore the additional table. [Restart tests](../../src-test/de/omegazirkel/risingworld/tools/PluginCatalogCacheTest.java).

Batch updates enter [PluginUpdateActions](../../src/de/omegazirkel/risingworld/tools/ui/PluginUpdateActions.java). Tools is staged first after descriptor validation. Success advances the queue and the last success schedules a single reload. [Ordering tests](../../src-test/de/omegazirkel/risingworld/tools/ui/PluginUpdateActionsTest.java).
