# Index: Distant Horizons Integration & Analytic LOD

Packages: `worldgen.column`, `worldgen.dh`, `mixin.dh` (65 files).
Paths relative to `src/main/java/org/example/aeroworld/`.

## `worldgen.column` (Analytic LOD Model)
- **AeroColumnModel** `[lod-core, 531L]` — Analytic vertical-column model of Layers 1–4 (`Span` list bottom-to-top, state + optional biome). Single source of truth for DH LOD & `validateSeedGen`. Includes Layer 1 strata/cave/lush cave/cenote/trees/ocean, Layer 2 islands/trees/bridges, Layer 3 bodies/rings/End City column, Layer 4 domes/tentacles.
  - `api`: `record Span`, `buildSpans(...)`, `mergeSpans`, `getBaseHeight`
- **AeroColumnWriter** `[lod-dh, 171L]` — Converts `Span`s to DH `DhApiTerrainDataPoint` list (top-to-bottom, air-filled, skylight 14 under water/ice else 15).
  - `api`: `toDataPoints(spans, minY, maxY[, yOffset])`, `getBlockStateWrapper`, `getBiomeWrapper`
- **AeroStructureCover** `[lod-core, 70L]` — Analytic Layer 3 `PLANET` End City miniature (`END_CITY_CLEARANCE` must match `EndCityStructureMixin`). `solve/Kind` unused in prod.
  - `api`: `solve(cx, cz, HighIslandGenerator)`, `sampleLayer3PlanetStructure(...)`
- **AeroTreeCover** `[lod-core, 242L]` — Deterministic Layer 1 tree trunk/canopy spans for LOD (4x4 cells, `SPHERE`/`CONE`/`FLAT`). Layer 2 uses `LowerIslandGenerator.sampleTreeColumn`.
  - `api`: `getRuleForBiome`, `sampleLayer1(...)`, `AeroTreeShape`, `Rule`, `TreeSpans`
- **SliceVote** `[lod-core, 137L]` — Pure-Java 2x2 column merge by Y-slice voting (`quorumBelow` for median ground top, `quantizeTop`, `unifyGround`, `carve`).
  - `api`: `carve(segs, lo, hi, fill)`, `vote(cols, key, empty)`
- **SliceVoteSelfCheck** `[selfcheck, 78L]` — Standalone check for `SliceVote`.

## `worldgen.dh` (DH Core, Caches, Limits, Diagnostics)
### Core & Binding
- **AeroSeedWorldGenBinding** `[dh-core, 125L]` — `DhApiLevelLoadEvent`: applies render distance/quality, binds `AeroSeedWorldGenerator` if `AeroWorldChunkGenerator` + config/world `dh_override` enabled (skipped if `-Daeroworld.dhOff`). `api`: `registerIfDhPresent()`
- **AeroSeedWorldGenerator** `[dh-core, 359L]` — `IDhApiWorldGenerator`: detail-0 leaves within `realChunkRadius+32` use DH real chunk gen (single-phase default, or two-phase via `AeroLeafLedger`); all else analytic (`AeroColumnModel` + `SliceVote` + `AeroStructureMarkers` + `AeroFastDistantTerrain`).
  - `api`: `generateLod(...)`, `generateApiChunks(...)`, `buildDominantSpans(...)`, `getReturnType`, `close`
- **AeroFastDistantTerrain** `[dh-core, 46L]` — Per-layer detail thresholds (`7/6/6` from `DhOverrideSettings`) & sub-sample counts (`1:6, 2:5, 3:4, else 3`); toggled by `/aeroworld DHopt`. `api`: `setEnabled/isEnabled`, `isLayerNCoarse(detail)`, `subsamplesForDetailLevel`
- **AeroLeafLedger** `[dh-core, 65L]` — Append-only binary set (`<world>/data/aeroworld_dh_leaves_<dim>.bin`) of detail-0 analytic sections for `-Daeroworld.dhTwoPhase`. `api`: `contains`, `add`, `key(lodX, lodZ)`
- **AeroLeafSlots** `[dh-core, 25L]` — Package-private atomic cap for concurrent real-leaf tasks (`0` = unlimited). `api`: `tryAcquire`, `release`, `get`
- **AeroPlayerAnchors** `[dh-core, 47L]` — Snapshots packed player XZ per dimension every 20 ticks for DH worker threads. `api`: `onLevelTick`, `nearestChebyshev`, `isWithin`
- **AeroReloadCoalescer** `[dh-core, 67L]` — Delays quad-tree reloads until section is quiet (`dhReloadQuietMs` 2500, `dhReloadHoldMs` 8000, `dhReloadExemptBelowDetail` 7). `api`: `trigger`, `releaseReady`, `noteBypass`, `pendingCount`, `drainStats`
- **AeroStructureIcon** `[dh-core, 114L]` — ASCII-layer voxel miniature for LOD; `shownOnLod` filters out underground/end-city structures. `api`: `forPath`, `of`, `column`, `shownOnLod`
- **AeroStructureMarkers** `[dh-core, 203L]` — Places structure icons on analytic LOD (details 0..5) via throwaway `ProtoChunk` `createStructures` per 32x32 cell. Disabled by `-Daeroworld.dhStructures=false`. `api`: `forSection`, `apply`, `Marker`, `Placed`
- **AeroThroughputLimits** `[dh-core, 285L]` — Central DH tuning hub: reads `dh*` flags & `AeroWorldConfig`, owns `AeroLeafSlots`, stats drains, `inFlightScale`/`queueScale`/`renderYieldLimit` (multiplied during `GenOptState.active`).
  - `api`: `realRadiusBlocks`, `renderYieldQueue`, `distantHorizonsThreadCount`, `trackRealLeaf`, `startRealLeaf`, `timedExecutor`, `recordAnalyticTask`, `recordChunksGenerated`
- **AeroVerticalReduce** `[dh-core, 116L]` — Prevents `RenderDataPointReducingList` from bridging air gaps when reducing vertical LOD segments (`shouldBlockGapMerge`, `forceReduceWithoutAirBridge`, `reduceToOneWithoutAirBridge`).
- **AeroSeedGenValidation** `[dh-core, 135L]` — Compares `AeroColumnModel.buildSpans` vs `getBaseColumn` and `AeroBiomeSource.columnBiomes` for `/aeroworld validateSeedGen`. `api`: `runValidation(ctx, count)`

### Caches & Experiments
- **AeroAdjacencyCache** `[dh-cache, 354L]` — Refcounted LRU+TTL cache (512 entries, 10s) of `FullDataSourceV2` sections for `StandInTerrainMixin`. `api`: `get(pos, loader)`, `Entry.get/release/close`, `invalidate`, `clear`, `size`, `logSummary`
- **AeroCompleteSectionCache** `[dh-cache, 135L]` — Bounded FIFO map (65536) of confirmed-complete positions for `CompleteSectionCacheMixin`. `api`: `isConfirmedComplete`, `markComplete`, `invalidate`, `clear`, `logSummary`
- **AeroCascadeLeaf** `[dh-exp, 82L]` — **UNWIRED** experiment (`dhCascadeLeafRadius`): skip pushing coarse data to distant detail-6 leaves.
- **AeroLeanRing** `[dh-exp, 37L]` — Experiment (`dhLeanRing`): 1-section height placeholder for 20x20 DH batch ring chunks + per-thread DH stage probe timers (`ring`, `light`, `hmap`, `direct`, `batch`, `lodbuild`). `api`: `begin`, `end`, `reset`, `height`

### Diagnostics (`-Daeroworld.dhPoolStats` / `dhStatsMixins`)
- **AeroAdjReadStats** `[dh-diag, 71L]` — Adjacent-section read timings (`getAdjForDirection`).
- **AeroExecutorSampler** `[dh-diag, 93L]` — Package-private 1s daemon sampling DH executors, server tick, GC, CPU into `AeroPoolStats`.
- **AeroGenStageStats** `[dh-diag, 73L]` — Nanosecond counters per chunk/DH stage (`genstages` log line).
- **AeroHybridStats** `[dh-diag, 277L]` — Queue gate/unsaved/remaining counters (30s log; fed only by `CanQueueStatsMixin`).
- **AeroPoolStats** `[dh-diag, 203L]` — Package-private DH pool wait/body times per detail + server health.
- **AeroPropStats** `[dh-diag, 81L]` — DH propagator up/down task wait/run times.
- **AeroReloadStats** `[dh-diag, 89L]` — Reload trigger/repeat histograms & rebuild counts (`Reload:` log line).
- **SelfChecks** `[selfcheck]` (11 files, standalone `main`, not runtime): `AeroAdjReadStatsSelfCheck` (27L), `AeroCascadeLeafSelfCheck` (37L), `AeroCoarseSampleSelfCheck` (186L), `AeroGenStageStatsSelfCheck` (46L), `AeroHybridStatsSelfCheck` (50L), `AeroLeafLedgerSelfCheck` (31L), `AeroLeafSlotsSelfCheck` (25L), `AeroPoolStatsSelfCheck` (70L), `AeroPropStatsSelfCheck` (27L), `AeroReloadCoalescerSelfCheck` (41L), `AeroReloadStatsSelfCheck` (29L), `AeroStructureIconSelfCheck` (40L), `AeroVerticalReduceSelfCheck` (123L). *(13 self-check files total)*

## `mixin.dh` (`aeroworld.mixins.json`, soft dependency, `DhWorldGenBorderMixinPlugin`)
- **DhWorldGenBorderMixinPlugin** `[mixin-dh, 69L]` — Gates all DH mixins on DH presence & `!dhOff`; gates stats/ring/coalesce mixins by flags. `api`: `shouldApplyMixin`, `onLoad`
- **BatchGenerationEnvironmentNeoforgeMixin** `[mixin-dh, 40L]` — `DhChunkGenerator#generateChunks`: applies `WORLD_GEN_BORDER` (`-Daeroworld.dhBorder`).
- **CompleteSectionCacheMixin** `[mixin-dh, 40L]` — `GeneratedFullDataSourceProvider#getPositionsToRetrieve`: skips confirmed-complete sections.
- **GeneratorBusyMixin** `[mixin-dh, 28L]` — `WorldGenerationQueue#isGeneratorBusy`: scales busy threshold by `IN_FLIGHT_SCALE` (4, 8x in genopt).
- **LeanRingMixin** `[mixin-dh, 94L]` — `DhChunkGenerator` / `ChunkFileReader`: DH stage probes (`dhPoolStats`) + 1-section ring chunks (`dhLeanRing`).
- **LodRenderSectionAdjDiagMixin** `[mixin-dh, 72L]` — `LodRenderSection#getRenderSourceForPos`: always-active missing-neighbour diagnostic + `AeroAdjacencyCache.logSummary`.
- **ReloadCoalesceMixin** `[mixin-dh, 69L]` — `LodQuadTree#queuePosToReload`, `reloadQueuedSections`: batches reloads via `AeroReloadCoalescer`.
- **RenderDataPointReducingListMixin** `[mixin-dh, 47L]` — `RenderDataPointReducingList`: redirects/injects `removeLeastImportantSegments`, `forceBottomToMerge`, `reduceToOne` to `AeroVerticalReduce` (prevents air-gap bridging).
- **RenderLoaderPriorityMixin** `[mixin-dh, 16L]` — `ThreadPoolUtil#setupThreadPools`: sets Render Loader pool priority (`RENDER_LOADER_PRIORITY`).
- **RetrievalQueueLimitMixin** `[mixin-dh, 15L]` — `GeneratedFullDataSourceProvider#getMaxRetrievalQueueCount`: multiplies limit by `QUEUE_SCALE`.
- **SaveDelayMixin** `[mixin-dh, 19L]` — `GeneratedFullDataSourceProvider#<init>`: sets LOD save delay (`SAVE_DELAY_MS`, default 1s).
- **SqliteTuningMixin** `[mixin-dh, 110L]` — `AbstractDhRepo`: SQLite pragmas (`cache_size`/`mmap_size` 256MB, `temp_store MEMORY`, `NORMAL` sync), `wal_checkpoint(TRUNCATE)` on close, cache invalidation.
- **StandInTerrainMixin** `[mixin-dh, 114L]` — `LodRenderSection#getRenderSourceForPos`: builds stand-in terrain from parent chain via `AeroAdjacencyCache`.
- **TranslucentAdjWallMixin** `[mixin-dh, 51L]` — `ColumnBox#makeAdjVerticalQuad`: cancels translucent side walls against empty/overlapping neighbours.
- **WorldGenSpeedGateMixin** `[mixin-dh, 24L]` — `ThreadPoolUtil#worldGenThreadsCanRun`: yields worldgen when render queue exceeds `renderYieldLimit` (optional `dhPausePropagation` experiment).
- **WorldGenUtilRegenRadiusMixin** `[mixin-dh, 17L]` — `WorldGenUtil#getMaxRegenDistanceInBlocks`: `2 * realChunkRadius + 128` (or `0`).
- **Stats Mixins** `[mixin-dh]` (flag-gated): `AdjReadStatsMixin` (45L, `dhPoolStats`), `CanQueueStatsMixin` (62L, `dhStatsMixins`), `PropagateStatsMixin` (39L, `dhPoolStats`), `ReloadStatsMixin` (41L, `dhPoolStats`).
- **NOT REGISTERED** (inactive): `LodQuadTreeRealRadiusMixin` (20L), `QueueOrderStatsMixin` (37L), `RegenGateStatsMixin` (42L).
