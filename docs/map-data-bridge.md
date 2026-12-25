# Local map data bridge

Add the OZ Tools dependency and import
`de.omegazirkel.risingworld.tools.bridge.MapDataBridge`. Admin Utils owns the
world's source data and registers the provider in local mode.

- From the renderer worker, use `isAvailable()` to check for a provider and
  `acquire()` to obtain the sole `Session`. An empty result can also indicate
  an existing session. Close the session when the worker stops.
- Call `pollTerrain(limit)` for up to 100 pending snapshots. At schema 1,
  heights are 32 × 32 little-endian floats, textures are 32 × 32 unsigned bytes,
  and the index is `localZ * 32 + localX`. Buffer positions are independent.
  `readTerrain(x, z)` gets a retained snapshot for a specific chunk.
- Call `pollSatellite(limit)` for up to 100 pending version descriptors.
  `findSatellite(x, z)` looks up a specific chunk. Call `readSatellite(version)`
  for one PNG, as a read-only buffer. An empty result means the version has
  been superseded or its image is unavailable.
- Use `acknowledgeTerrain(snapshot.version())` or
  `acknowledgeSatellite(version)` after durably storing the rendered result
  or the work required to reproduce it. Acknowledgements are idempotent while
  the version is current. A false result means the version has changed or
  disappeared. Poll again to pick up changes.

Polls are repeatable until acknowledged. The consumer may replay work after a
crash or failed acknowledgement. The provider may supersede previously polled
versions. A provider shutdown drains the in-flight call and invalidates the
session. `isCurrent()` allows checking the handle and data calls through stale
handles fail with `IllegalStateException`. Acquire a new session after the provider
returns. All reads and acknowledgements require a worker thread.
