# Index: Core, Config, Commands, Events & Structures Queue

Packages: `(root)`, `config`, `registry`, `client`, `command`, `event`, `spawning`, `structure`, `mixin.client` (27 files).
Paths relative to `src/main/java/org/example/aeroworld/`.

## `(root)` & `registry`
- **AeroWorld** `[entry, 91L]` — `@Mod` entry. Registers config, registries, `IslandStructureScheduler`, game-bus listeners, DH binding; registers `physical_structures:tank21` on `FMLLoadCompleteEvent`; invalidates `StructureSizeCache` on `/reload`.
  - `api`: `AeroWorld(IEventBus, ModContainer)`, `MOD_ID`, `static structureScheduler`, `registerAeroStructures()`
- **AeroDimensions** `[registry, 19L]` — `DeferredRegister` for `CHUNK_GENERATOR` (`aeroworld:aero_generator`).
  - `api`: `CHUNK_GENERATORS`, `AERO_CHUNK_GENERATOR`
- **AeroRegistries** `[registry, 34L]` — Registers `aero_biome_source`, `deep_lake_monument` placement, triggers `AeroDimensions`.
  - `api`: `register(IEventBus)`
- **AeroResourceKeys** `[registry, 24L]` — `ResourceKey` constants for `aeroworld:aeroworld` dimension type, level stem, level.
- **AeroWorldPreset** `[doc-only, 5L]` — Placeholder; preset is datapack JSON only.

## `config`
- **AeroWorldConfig** `[config, 80L]` — Client `ModConfigSpec` (`config/aeroworld-client.toml`, `[distant_horizons]`): `DH_*` holders (`dhOverrideEnabled`, `throughputLogIntervalSec`, `adjacencyCache*`, `completeSectionCache*`, `extendedRenderDistance*`, `horizontalQuality`, `realChunkRadius`, `renderYieldQueue`). Server threads fall back to defaults if unloaded.
  - `api`: `register(ModContainer)`, `static DH_*`
- **AeroWorldSettings** `[config, 33L]` — Root codec `aero_settings` in dimension JSON: `(Layer2Settings, Layer3Settings, Layer4Settings, DhOverrideSettings)`.
- **DhOverrideSettings** `[config, 28L]` — Codec `dh_override`: `enabled`, `layer2/3/4DetailThreshold` (7/6/6), `throughputLogIntervalSec` (unused; runtime uses `AeroWorldConfig`), `DEFAULT`.
- **Layer2Settings** `[config, 55L]` — Codec for Layer 2: `spawnChance`, `gridChunks`, `min/maxRadius`, `maxHeight`, `yVariance`, `bridgeChance`, `bridgeMaxRange`.
- **Layer3BodySettings** `[config, 70L]` — Codec split from `Layer3Settings` (16-field limit): meteorite wall/crater, ring inner/mid/outer factors, `ringCellSize`, `ringSparsityMask`.
- **Layer3Settings** `[config, 62L]` — Codec for Layer 3: `spawnChance`, `gridChunks`, `min/maxRadius`, `maxHeight`, `noiseDeform`, `body` (`Layer3BodySettings`) with delegate accessors.
- **Layer4Settings** `[config, 58L]` — Codec for Layer 4: `spawnChance`, `gridChunks`, `min/maxRadius`, `min/maxHeight`, `tentacleCount`, `tentacleMin/MaxLen`, `tentacleBend`.

## `client` & `mixin.client`
- **AeroWorldClientEvents** `[client, 91L]` — `Dist.CLIENT` `@EventBusSubscriber`. During `GenOptState`: caps FPS to 30, sets min render/sim distance, mutes master volume/music, minimal particles, disables `pauseOnLostFocus`, draws HUD notice; restores on off/unload. `onScreenInit` is empty.
  - `api`: `onScreenInit`, `onClientTick`, `onRenderGui`
- **GameRendererMixin** `[mixin, 24L]` — `GameRenderer#renderLevel` HEAD (`aeroworld_client.mixins.json`): while `GenOptState.renderOff`, clears framebuffer to black, runs `GenOptMode.runDhRenderTasks()`, cancels level render (GUI stays visible).

## `command`
- **AeroWorldCommands** `[command, 726L]` — `/aeroworld`: `forcePlacePending`, `findIsland2 <type> <tier>`, `findIsland3 meteorite|planet`, `findIsland4`, `validateSeedGen <count>`, `DHopt enable|disable`, `genopt on [lite] [minutes]|off`, `biomeAt <x> <z>`.
  - `api`: `register(RegisterCommandsEvent)`
- **GenOptMode** `[command, 205L]` — `/aeroworld genopt` logic: freezes server ticks, boosts `DH-*` thread priorities & lowers client threads (re-applied every 100 ticks), runs DH render tasks via reflection; without `lite`, does one save + `noSave` + min view/sim distance. Auto-offs after 30s DH silence or timer; restores all on disable/`ServerStoppingEvent`.
  - `api`: `enable(server, lite)`, `disable(server)`, `onServerStopping`, `onServerTick`, `runDhRenderTasks()`
- **GenOptState** `[command, 38L]` — Shared volatile flags (`active`, `renderOff`, `minDistance`) + DH in-flight task counter & silence timer (`autoOffReason`). No client imports (server-safe).
- **GenOptStateSelfCheck** `[selfcheck, 17L]` — Standalone `main` check for `GenOptState.autoOffReason`.

## `event` & `spawning`
- **AeroStructureListener** `[event, 29L]` — `PhysicalStructurePlacedEvent` post-placement hook.
  - `api`: `onStructurePlaced(event)`
- **ProximityTriggerHandler** `[event, 268L]` — `aeroworld` dimension level-tick: flushes `IslandStructureScheduler` -> `PendingStructureData` every tick; every 20 ticks (skipped if `GenOptState.active`) checks players within 96 XZ / 128 Y of Layer 2/3 surface, verifies chunks ready & space clear, places physical structure with retry/backoff.
  - `api`: `onLevelTick(LevelTickEvent.Post)`, `forcePlaceAll(ServerLevel)`
- **ShorelineWaveHandler** `[event, 861L]` — Self-contained shoreline wave sim (tick step 10, Y -10..90): BFS water rings 0..7 advance, hold 40t, retract, sponge cleanup. Skips when ticks frozen.
  - `api`: `onLevelTick(LevelTickEvent.Post)`, `WaveBlock`, `Wave`
- **SpawnerProximityHandler** `[event, 137L]` — Every 20t in AeroWorld (Y 250..450), scans radius-2 chunks for `physical_structures:structure_spawner` within 10 blocks and triggers via reflection. Skips when ticks frozen.
  - `api`: `onLevelTick(LevelTickEvent.Post)`
- **LayerSpawnRestriction** `[event, 28L]` — `FinalizeSpawnEvent` subscriber: cancels mob spawns on Layer 3 (Y 1000..1100) and Layer 4 (Y >= 1900) in AeroWorld.
  - `api`: `onFinalizeSpawn(FinalizeSpawnEvent)`

## `structure` (Physical-structure queue)
- **IslandStructureScheduler** `[structure, 53L]` — Thread-safe queue filled on worldgen threads (`enqueue(x, z, id)`), drained on server thread to `PendingStructureData`. Deduplicates by centre chunk.
  - `api`: `enqueue(int, int, ResourceLocation)`, `flushToPersistence(ServerLevel)`, `resetSeenChunks()`
- **PendingStructureData** `[structure, 125L]` — `SavedData` queue: `Entry(pos, id, attempts, nextRetryTick)` (backoff 20<<attempts max 200, max 10 attempts, unique by `(id, x, z)`).
  - `api`: `getOrCreate(ServerLevel)`, `addEntry(pos, id)`, `Entry.isReadyToRetry/isExhausted/withNextRetry`
- **StructurePlacementHelper** `[structure, 75L]` — Reads NBT size without template instantiation, checks footprint chunks `FULL` and clear space above surface.
  - `api`: `getStructureSize`, `areChunksReady`, `isSpaceClear`
- **StructureSizeCache** `[structure, 39L]` — In-memory NBT size cache (caches missing too); invalidated on `/reload`.
  - `api`: `getSize(ServerLevel, ResourceLocation)`, `invalidate()`
