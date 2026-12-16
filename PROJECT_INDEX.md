# AeroWorld - Project Index

Code card catalog and dependency graph of everything under `src/`. Verified against the code on 2026-12-06 (git a744662, working tree). Minecraft 1.21.1, NeoForge 21.1.x, Java 21, root package `org.example.aeroworld`.

## How to read this file

- Java paths are relative to `src/main/java/org/example/aeroworld/`. Resource paths are relative to `src/main/resources/` unless stated.
- Card: `**Name** [tag] kind, lines - purpose`, then optional `api` (key entry points, not exhaustive), `uses` (project classes it references), `usedBy` (project classes that reference it).
- `uses` / `usedBy` are computed from source by whole-word match of top-level class names with comments and strings removed (same-package references included). Edges through Mixin targets, JSON, codecs, reflection and `mixins.json` are NOT in the graph; they are described in the cards and in the sections below. Self-checks are left out of the graph. References to `AeroWorld` that only read `MOD_ID` are omitted. `HUB` means more than 12 referencing classes (list omitted).
- `UNWIRED` / `NOT REGISTERED` / `usedBy: NONE` mark code that nothing executes today.
- Tags: entry, event, command, client, config, registry, structure (placement queue), gen-core, gen-layer (island layers), gen-layer1 (surface layer), structure-gen (start validation), vault, biome, cache, noise, util, data, lod-core (analytic LOD model), lod-dh (DH adapters), dh-core, dh-cache, dh-diag (measurement only), dh-exp (experiment), mixin (vanilla), mixin-dh (Distant Horizons), selfcheck (standalone main), doc-only.
- Update rule: when a file is added, removed or its role changes, change its card in the same commit, and keep the date and hash above current. Keep descriptions factual (what it does, who calls it); no history, no TODOs.


## Files per package

| Package | Files |
|---|---|
| `org.example.aeroworld.client` | 1 файл |
| `org.example.aeroworld.command` | 1 файл |
| `org.example.aeroworld.config` | 7 файлов |
| `org.example.aeroworld.event` | 4 файла |
| `org.example.aeroworld.mixin.dh` | 22 файла |
| `org.example.aeroworld.mixin.structure` | 6 файлов |
| `org.example.aeroworld.registry` | 4 файла |
| `org.example.aeroworld.spawning` | 1 файл |
| `org.example.aeroworld.structure` | 4 файла |
| `org.example.aeroworld.worldgen` | 1 файл |
| `org.example.aeroworld.worldgen.biome` | 4 файла |
| `org.example.aeroworld.worldgen.cache` | 6 файлов |
| `org.example.aeroworld.worldgen.carver` | 1 файл |
| `org.example.aeroworld.worldgen.column` | 6 файлов |
| `org.example.aeroworld.worldgen.dh` | 34 файла |
| `org.example.aeroworld.worldgen.feature` | 1 файл |
| `org.example.aeroworld.worldgen.feature.vault` | 7 файлов |
| `org.example.aeroworld.worldgen.layer` | 17 файлов |
| `org.example.aeroworld.worldgen.noise` | 3 файла |
| `org.example.aeroworld.worldgen.structure` | 9 файлов |
| `org.example.aeroworld.worldgen.util` | 3 файла |

The root package holds 1 file (AeroWorld, not checkable by the script because its pattern needs a sub-package); `mixin` has no files of its own. Total under `src`: 142 `.java` files, the same number the script prints as "Your .java files".

## Layers (values verified in code)

| Layer | Y range | Generator | LAYER_ID (cache key) | Settings |
|---|---|---|---|---|
| 1 surface | -64..300, SEA_LEVEL 0 | worldgen/layer/Layer1TerrainGenerator | - | fixed in code |
| 2 lower islands | 400..500 | worldgen/layer/LowerIslandGenerator | 0 | config/Layer2Settings |
| 3 high bodies | 1000..1100 | worldgen/layer/HighIslandGenerator | 1 | config/Layer3Settings (+Layer3BodySettings) |
| 4 jellyfish | 1900..2031 | worldgen/layer/UpperIslandGenerator | 2 | config/Layer4Settings |

Dimension: min_y -64, height 2096, `getGenDepth` 2164, `getSeaLevel` 0 (dimension_type JSON logical_height 2096).

## Runtime flows (follow the arrows through the cards)

1. Boot: `AeroWorld` ctor -> `AeroWorldConfig.register`, `AeroRegistries.register` (-> `AeroDimensions` chunk generator codec, `aero_biome_source`, `deep_lake_monument` placement), event listeners (`ProximityTriggerHandler`, `SpawnerProximityHandler`, `ShorelineWaveHandler`, `AeroStructureListener`, `AeroWorldCommands`, `AeroPlayerAnchors`, `AeroBiomeRegistryCache`), `AeroSeedWorldGenBinding.registerIfDhPresent`. On FMLLoadComplete: register physical structure `physical_structures:tank21`.
2. Chunk generation (`AeroWorldChunkGenerator`): `fillFromNoise` -> `Layer1TerrainGenerator.fillTerrain`, then `LowerIslandGenerator` / `HighIslandGenerator` / `UpperIslandGenerator.fillChunk` for each layer overlapping the chunk Y range (all through `SectionDirectChunkWriter`), `Layer2StructurePlacer` -> `IslandStructureScheduler.enqueue` (inside the Layer 2 fill). Then the separate `buildSurface` stage -> `Layer1TerrainGenerator.buildSurface` (on mountain columns with a lush cave it writes only the 2-block crust). `fillTerrain` also cuts and decorates the lush cave inside mountains. `applyBiomeDecoration` -> vanilla decoration, `StructureSupportValidator.postPlacementCleanup`, `Layer1OreFilter`, Layer 2 island trees, `Layer2/3/4VaultTrialPlacer` (-> `IslandVaultTrialGenerator`), `AncientCityIslandSupportPlacer`. `applyCarvers` only lazily initialises the seed (no carving).
3. Structure starts: `createStructures` -> `StructureSupportValidator.validate` (-> `StructureCategoryResolver`, `TerrainColumnSampler`, `ValidationResult`); vanilla structure mixins in `mixin/structure` change End City, Nether fortress and ocean monument placement.
4. Physical structure placement (tank21 on RICH Layer 2 islands): worldgen thread `IslandStructureScheduler.enqueue` -> server thread `flushToPersistence` -> `PendingStructureData` -> `ProximityTriggerHandler` (player within 96 XZ / 128 Y; `StructurePlacementHelper`, `StructureSizeCache`) -> `PhysicalStructures` -> `AeroStructureListener`. Forced by `/aeroworld forcePlacePending`.
5. Distant Horizons LOD: `AeroSeedWorldGenBinding` -> `AeroSeedWorldGenerator.generateLod`. Detail-0 leaves near a player (`AeroPlayerAnchors`, realChunkRadius) are handed to DH's real chunk generator (single-phase by default, `AeroLeafLedger` with dhTwoPhase); all other sections are analytic: `AeroColumnModel.buildSpans` -> `AeroColumnModel.buildSpans` (-> `AeroStructureCover`, `AeroTreeCover`, `Layer1ColumnCache`, the layer generators, `AeroBiomeSource`) -> `AeroStructureMarkers` / `SliceVote` merge -> `AeroColumnWriter` data points. Limits and pacing: `AeroThroughputLimits` + `mixin/dh`. Caches: `AeroAdjacencyCache`, `AeroCompleteSectionCache`. Validation: `AeroSeedGenValidation` (`/aeroworld validateSeedGen`).

## Biome maps (field and configured copy)

`AeroWorldChunkGenerator` holds two `AeroBiomeSource` instances. The user-facing description (flags, old worlds, rollback, checklist) is in `docs/BIOME_OVERLAY.md`; this is the code map.

| | Field | Configured copy |
|---|---|---|
| Created | super call in the `AeroWorldChunkGenerator` constructor | `applySeed`: `withSeed(seed).withRingChecker(layer1)` of the field |
| Read through | `createBiomes` (real chunks), `getAeroBiomeSource` (LOD, `biomeAt`), `fieldBiomeSource` (`/locate biome`, via `LocateBiomeSourceMixin`) | `getBiomeSource()` (structure start checks, monument surroundings) |
| Temperature, humidity | `DEFAULT_SEED` | world seed |
| Terrain inputs | frozen `FIELD_*` (continentality 0.2, erosion, ridge and plateau 0), real only for the layers in `OVERLAY` and the biomes in `LAND` (after `attachTerrain`) | all real, overlay null (no river layer) |

- One formula: `AeroBiomeSource.resolveFieldBiomeAt`, used by `getNoiseBiome`, `getLayer1BiomeName` and `Layer1TerrainGenerator.isJungle`, so cenotes follow the field map. For continentality >= 0 with frozen erosion, ridge and plateau the ladder does not depend on continentality, which is why the layer `water` leaves the land layout unchanged.
- `biomeOverlay=none` with an empty `biomeLand`: the field is never given terrain and equals the map from before the layers (the parity self-check compares it with the old inline formulas).
- `biomeSync=true`: the field is reconfigured in place (world seed, Layer 1, all inputs real); `OVERLAY` and `LAND` are not used.
- `/aeroworld biomeAt` prints the formula, field and configured results and marks a difference of type (ocean, lake, land) as MISMATCH.

## Java cards

### (root)  - Mod entry
- **AeroWorld** [entry] class, 91L - Mod entry point (@Mod). The constructor registers config and registries, creates the IslandStructureScheduler, and wires game-bus listeners (reload listener, AeroBiomeRegistryCache start/stop, ProximityTriggerHandler, SpawnerProximityHandler, ShorelineWaveHandler, AeroStructureListener, AeroWorldCommands, AeroPlayerAnchors tick) and the DH binding; registers physical structure tank21 after load complete; invalidates StructureSizeCache on /reload. Holds static MOD_ID and structureScheduler (AeroWorldChunkGenerator replaces the scheduler each time it applies a seed). LayerSpawnRestriction and AeroWorldClientEvents subscribe themselves through @EventBusSubscriber, not here.
   - api: AeroWorld(IEventBus, ModContainer); static structureScheduler; private registerAeroStructures()
   - uses: AeroBiomeRegistryCache, AeroPlayerAnchors, AeroRegistries, AeroSeedWorldGenBinding, AeroStructureListener, AeroWorldCommands, AeroWorldConfig, IslandStructureScheduler, ProximityTriggerHandler, ShorelineWaveHandler, SpawnerProximityHandler, StructureSizeCache
   - usedBy: AeroWorldChunkGenerator, Layer2StructurePlacer, ProximityTriggerHandler

### config  - Config spec + codec settings records
- **AeroWorldConfig** [config] class, 80L - ModConfigSpec (type CLIENT) for config/aeroworld-client.toml, section [distant_horizons], values held in DH_* fields: dhOverrideEnabled (true), throughputLogIntervalSec (30), adjacencyCacheEnabled (true), adjacencyCacheSize (512), adjacencyCacheTtlSec (10), completeSectionCacheEnabled (true), completeSectionCacheSize (65536), extendedRenderDistanceEnabled (false), extendedRenderDistanceChunks (128), horizontalQuality (HIGH), realChunkRadius (64 chunks; 0 = no real-chunk leaves), renderYieldQueue (2500). Read by DH classes only; callers on server threads must tolerate an unloaded config (they fall back to a default).
   - api: register(ModContainer); static DH_* value holders
   - usedBy: AeroAdjacencyCache, AeroCompleteSectionCache, AeroSeedWorldGenBinding, AeroSeedWorldGenerator, AeroThroughputLimits, AeroWorld
- **AeroWorldSettings** [config] record, 33L - Root codec record `aero_settings` stored inside the dimension JSON generator: layer2, layer3, layer4, dhOverride. Default-valued fallback ctor omits dhOverride.
   - api: record(Layer2Settings, Layer3Settings, Layer4Settings, DhOverrideSettings)
   - uses: DhOverrideSettings, Layer2Settings, Layer3Settings, Layer4Settings
   - usedBy: AeroWorldChunkGenerator
- **DhOverrideSettings** [config] record, 28L - Codec record (JSON key dh_override): enabled flag, per-layer detail-level thresholds (layer2/3/4DetailThreshold, defaults 7/6/6, read by AeroFastDistantTerrain) and throughputLogIntervalSec, which is decoded but never read (the runtime interval comes from AeroWorldConfig). Has DEFAULT.
   - usedBy: AeroFastDistantTerrain, AeroWorldSettings
- **Layer2Settings** [config] record, 55L - Codec record for lower islands: spawnChance, gridChunks, min/maxRadius, maxHeight, yVariance, bridgeChance, bridgeMaxRange. Validates ranges in ctor.
   - usedBy: AeroWorldSettings, LowerIslandGenerator
- **Layer3BodySettings** [config] record, 70L - Codec record split out of Layer3Settings (16-field codec limit): meteorite wall thickness, crater threshold/min bottom, ring inner/mid/outer factors, ringCellSize, ringSparsityMask.
   - usedBy: Layer3Settings
- **Layer3Settings** [config] record, 62L - Codec record for high islands: spawnChance, gridChunks, min/maxRadius, maxHeight, noiseDeform, nested body (Layer3BodySettings). Exposes body fields through delegate accessors.
   - uses: Layer3BodySettings
   - usedBy: AeroWorldSettings, HighIslandGenerator
- **Layer4Settings** [config] record, 58L - Codec record for jellyfish islands: spawnChance, gridChunks, min/maxRadius, min/maxHeight, tentacleCount, tentacleMinLen/tentacleMaxLen, tentacleBend.
   - usedBy: AeroWorldSettings, UpperIslandGenerator

### registry  - Deferred registers and resource keys
- **AeroDimensions** [registry] class, 19L - DeferredRegister for CHUNK_GENERATOR codecs; registers `aeroworld:aero_generator` -> AeroWorldChunkGenerator codec.
   - api: CHUNK_GENERATORS, AERO_CHUNK_GENERATOR
   - uses: AeroWorldChunkGenerator
   - usedBy: AeroRegistries
- **AeroRegistries** [registry] class, 34L - Registers BIOME_SOURCE `aero_biome_source` and STRUCTURE_PLACEMENT `deep_lake_monument`, and triggers AeroDimensions registration on the mod bus.
   - api: register(IEventBus)
   - uses: AeroBiomeSource, AeroDimensions, DeepLakeMonumentPlacement
   - usedBy: AeroWorld, DeepLakeMonumentPlacement
- **AeroResourceKeys** [registry] class, 24L - ResourceKey constants for the `aeroworld:aeroworld` dimension type, level stem and level. Used for dimension checks.
   - usedBy: LayerSpawnRestriction
- **AeroWorldPreset** [doc-only] class, 5L - Placeholder: documents that the world preset is registered purely via datapack JSON. No code references it.

### client  - Client-only events
- **AeroWorldClientEvents** [client] class, 88L - Client-only (Dist.CLIENT) @EventBusSubscriber. The ScreenEvent.Init.Post handler body is empty (the world-creation preset button comes from the datapack tag). While genopt is on, the client tick handler caps the FPS option to 30 (Distant Horizons takes its render-thread task budget from that option), sets the minimum render and simulation distance (the single-player server reads them from the client options every tick) and restores both from the saved values; it clears the GenOptState flags when the client has no world. The GUI render handler draws a notice with the way back. While genopt is on it also sets the master volume to 0 and stops playing sounds and music, sets particles to minimal and switches pauseOnLostFocus off (saved values restored with the FPS cap).
   - api: onScreenInit(ScreenEvent.Init.Post), onClientTick, onRenderGui
   - uses: GenOptState

### command  - /aeroworld commands
- **AeroWorldCommands** [command] class, 722L - Brigadier command tree `/aeroworld`: forcePlacePending, findIsland2 <islandType> <tier>, findIsland3 meteorite|planet, findIsland4, validateSeedGen <count>, DHopt enable|disable, genopt on [lite] [minutes]|off (delegates to GenOptMode: the CPU goes to chunk loading), biomeAt <x> <z> (LOD formula and top blocks per detail level, real biome and blocks, field and configured source results with a MISMATCH mark). Dev/ops tooling only.
   - api: register(RegisterCommandsEvent)
   - uses: AeroBiomeSource, AeroColumnModel, AeroFastDistantTerrain, AeroSeedGenValidation, AeroSeedWorldGenerator, AeroWorldChunkGenerator, BiomeOverlay, BodyType, ChunkKey, HighIslandGenerator, IslandData, IslandPlacer, Layer2VaultTrialPlacer, LowerIslandGenerator, ProximityTriggerHandler, UpperIslandGenerator, VaultTrialSpawnTier
   - usedBy: AeroWorld

- **GenOptMode** [command] class, 208L - Logic of /aeroworld genopt on [lite] [minutes]|off. Switches itself off once DH generation is silent for 30 s (GenOptState.autoOffReason) or after the optional timer; the check runs every 20 server ticks and broadcasts the reason. Always: freezes server ticks, sets GenOptState.renderOff (single player), runDhRenderTasks() runs DH's RenderThreadTaskHandler by reflection (soft dependency) in place of the cancelled frame, raises priority of threads named DH-* and lowers the client threads (render, sound, chunk render tasks, downloads); the priorities are re-applied every 100 server ticks because DH creates threads lazily. Without lite: one full save, then ServerLevel.noSave on every level (like /save-off), and the minimum view and simulation distance (the player list on a dedicated server, GenOptState.minDistance in single player). Everything changed is remembered and restored by disable and on ServerStoppingEvent, so leaving the world never leaves the saving off. Logs the live thread names with priorities once on enable. Also (both modes): sets GenOptState.active (deeper DH queues, no render yield, structure placement paused); the DH thread count, run-time ratio and preset are left to the user; on a client the client side mutes sound and music, sets particles to minimal and stops pausing on focus loss (see AeroWorldClientEvents).
   - api: enable(server, lite), disable(server), onServerStopping, onServerTick
   - uses: GenOptState
   - usedBy: AeroWorldCommands
- **GenOptState** [command] class, 34L - Also counts DH generation tasks in flight and the last activity time (fed by AeroSeedWorldGenerator.generateLod) and decides the auto-off (autoOffReason; ponytail: queue emptiness is inferred from generator silence, not read from the DH queue). Static volatile flags renderOff and minDistance shared by GenOptMode (server thread) and the client side (game renderer mixin, client events) inside one JVM. No client imports, so it loads on a dedicated server too, where the flags stay false. `active` is true while genopt is on; read by ProximityTriggerHandler and AeroThroughputLimits.
   - api: renderOff, minDistance
   - usedBy: AeroWorldClientEvents, GenOptMode, GameRendererMixin
- **GenOptStateSelfCheck** [selfcheck] class, 16L - Standalone `main` self-check (javac + java -ea) for GenOptState.autoOffReason: timer, generator silence, tasks in flight, countdown not before enabling. Not part of the mod runtime.

### event  - Game-bus tick/placement handlers
- **AeroStructureListener** [event] class, 29L - NeoForge-bus static listener for PhysicalStructurePlacedEvent (after Sable sub-level assembly). Post-placement hook for AeroWorld structures.
   - api: onStructurePlaced(event)
   - usedBy: AeroWorld
- **ProximityTriggerHandler** [event] class, 267L - Level-tick handler for dimensions whose dimension type is in the aeroworld namespace. Every tick it flushes the scheduler queue to PendingStructureData; every 20 ticks, for each pending entry whose backoff expired and which has a player within 96 blocks XZ and within 128 blocks of the Layer 2 (Y 390..510) or Layer 3 (Y 990..1150) surface window, it finds the real island surface (heightmap, then a column scan), checks chunks ready and, from the third attempt, space clear, then places the physical structure (excraft ids go through StructureSourceProviderRegistry) with retry/backoff. forcePlaceAll loads the 5x5 chunks around each pending entry and places it (used by /aeroworld forcePlacePending). Skips the pending-structure scan while GenOptState.active (the scheduler flush still runs).
   - api: onLevelTick(LevelTickEvent.Post); forcePlaceAll(ServerLevel) used by the command
   - uses: AeroWorld, PendingStructureData, StructurePlacementHelper, StructureSizeCache
   - usedBy: AeroWorld, AeroWorldCommands
- **ShorelineWaveHandler** [event] class, 861L - Level-tick wave simulation on shorelines (tick step 10): BFS rings of water levels 0..7 advance toward land, hold 40 ticks, then retract; applies sponge cleanup; Y filter -10..90. Self-contained, no worldgen dependency. Does nothing while ticks are frozen (runsNormally() false).
   - api: onLevelTick(LevelTickEvent.Post); records WaveBlock, Wave
   - usedBy: AeroWorld
- **SpawnerProximityHandler** [event] class, 137L - Level-tick handler (every 20 ticks, AeroWorld dimension only): scans chunks (radius 2) around players whose Y is in 250..450 for `physical_structures:structure_spawner` blocks within 10 blocks of the player and triggers them through reflection. Does nothing while ticks are frozen (runsNormally() false).
   - api: onLevelTick(LevelTickEvent.Post)
   - usedBy: AeroWorld

### spawning  - Mob spawn rules
- **LayerSpawnRestriction** [event] class, 28L - FinalizeSpawnEvent subscriber: cancels all mob spawning in the AeroWorld dimension on Layer 3 (Y 1000..1100) and Layer 4 (Y >= 1900).
   - api: onFinalizeSpawn(FinalizeSpawnEvent)
   - uses: AeroResourceKeys, HighIslandGenerator, UpperIslandGenerator

### structure  - Physical-structure placement queue (server thread)
- **IslandStructureScheduler** [structure] class, 53L - Thread-safe queue filled from worldgen threads (enqueue with island block XZ + structure id, no Y) and drained on the server thread into PendingStructureData. Deduplicates by the chunk of the island centre (seen-chunk set; resetSeenChunks has no caller).
   - api: enqueue(int,int,ResourceLocation); flushToPersistence(ServerLevel); resetSeenChunks()
   - uses: PendingStructureData
   - usedBy: AeroWorld, AeroWorldChunkGenerator
- **PendingStructureData** [structure] class extends SavedData, 125L - SavedData persisting the queue of structures waiting to be placed. Entry(pos, id, attempts, nextRetryTick): retry delay 20 ticks << attempts capped at 200, exhausted after 10 attempts; entries are unique by (id, x, z).
   - api: getOrCreate(ServerLevel); addEntry(pos,id); Entry.isReadyToRetry/isExhausted/withNextRetry
   - usedBy: IslandStructureScheduler, ProximityTriggerHandler
- **StructurePlacementHelper** [structure] class, 75L - Static helpers for safe physical-structure placement: read NBT size without instantiating a template, check all footprint chunks are FULL, check free space above the surface.
   - api: getStructureSize; areChunksReady; isSpaceClear
   - usedBy: ProximityTriggerHandler, StructureSizeCache
- **StructureSizeCache** [structure] class, 39L - In-memory cache of NBT structure sizes (a missing structure is cached as missing too); invalidated on datapack reload.
   - api: getSize(ServerLevel, ResourceLocation); invalidate()
   - uses: StructurePlacementHelper
   - usedBy: AeroWorld, ProximityTriggerHandler

### worldgen  - Dimension ChunkGenerator
- **AeroWorldChunkGenerator** [gen-core] class extends NoiseBasedChunkGenerator, 504L - The dimension ChunkGenerator (extends NoiseBasedChunkGenerator; super is invoked only in createState, createStructures and applyBiomeDecoration). Owns all layer generators and caches, lazily seeded via createState/initializeWithSeed; applying a seed also recreates AeroWorld.structureScheduler. Pipeline: fillFromNoise -> Layer1 fillTerrain, then lower/high/upper fillChunk per Y overlap (Layer 2 also calls Layer2StructurePlacer); buildSurface is a separate stage -> Layer1 buildSurface; applyBiomeDecoration -> vanilla decoration, structure postPlacementCleanup, Layer1OreFilter, Layer 2 island trees (clearVanillaVegetationInCentralZone + placeTreesInRegion), Layer2/3/4 vault/trial placers, Ancient City support. createStructures runs vanilla generation with the IS_GENERATING thread-local set, then validates every start and reference via StructureSupportValidator. minY -64, genDepth 2164, seaLevel 0. Holds two biome source instances, the field and the configured copy (see Biome maps above). Flags -Daeroworld.biomeSync, biomeOverlay, biomeLand. Every stage (createBiomes, createStructures, fillFromNoise, buildSurface and the four parts of applyBiomeDecoration: vanilla features, cleanup, ore filter, island/vault/Ancient City tail) is timed through AeroGenStageStats (only with dhPoolStats). createBiomes always fills the biomes on the calling thread from fieldBiomeSource without the vanilla noise chunk and the background pool hop; sections above layer 1 (about 108 of 131) get copies of one biome container instead of 64 writes each.
   - api: getLowerIslands/getHighIslands/getUpperIslands/getLayer1Terrain/getSettings/getAeroBiomeSource/fieldBiomeSource; getBaseColumn; initializeWithSeed(long); CODEC
   - uses: AeroBiomeSource, AeroColumnModel, AeroWorld, AeroWorldSettings, AncientCityIslandSupportPlacer, ChunkAccessWriter, ChunkIslandCache, ChunkKey, ChunkWriter, HighIslandGenerator, IslandData, IslandStructureScheduler, IslandVaultTrialCache, Layer1FlatGenerator, Layer1OreFilter, Layer1TerrainGenerator, Layer2StructurePlacer, Layer2VaultTrialPlacer, Layer3VaultTrialPlacer, Layer4VaultTrialPlacer, LowerIslandGenerator, SectionDirectChunkWriter, StructureSupportValidator, UpperIslandGenerator, ValidationResult
   - usedBy: AeroDimensions, AeroSeedGenValidation, AeroSeedWorldGenBinding, AeroSeedWorldGenerator, AeroStructureMarkers, AeroWorldCommands, DeepLakeMonumentPlacement, EndCityStructureMixin, Layer1TerrainGenerator, LocateBiomeSourceMixin, NetherFortressStructureMixin, OceanMonumentStructureMixin

### worldgen/biome  - Biome source and registry cache
- **AeroBiomeRegistryCache** [biome] class, 67L - Caches the full dynamic biome registry (including aeroworld:* clones) when the server is about to start so biome lookup works off the main thread; get(id) caches found holders only. The server, render and main threads get an empty result while the registry is not ready, other threads wait for it. Cleared on server stop.
   - api: get(ResourceLocation) -> Optional<Holder<Biome>>
   - usedBy: AeroBiomeSource, AeroWorld
- **AeroBiomeSource** [biome] class extends BiomeSource, 536L - BiomeSource in two roles (see Biome maps above). Field instance: temperature and humidity from DEFAULT_SEED, land layout from frozen terrain inputs (FIELD_*), real terrain inputs only for the layers of -Daeroworld.biomeOverlay (OVERLAY) and the biomes of -Daeroworld.biomeLand (LAND), attached by attachTerrain. Configured copy: world seed, Layer 1, every input real. resolveFieldBiomeAt is the single formula for both (also used by Layer1TerrainGenerator.isJungle); resolveLayer1Biome is the pure ladder (deep_lake, ocean, beach, plateau, ridge, peaks, climate). Also deep_dark by position and aeroworld:* biomes for islands. Reconfigurable per seed; wraps a vanilla multi-noise delegate. Nested Params, TerrainReal, BiomeColumnCache, ColumnBiomes (layer 1 and island biome of one 4x4 quart cell for the analytic LOD path: temperature and humidity computed once, kept in the per-thread cache so the 16 columns of a cell share it, island biome resolved on first use).
   - api: getNoiseBiome; getLayer1BiomeName; columnBiomes(x,z); static resolveLayer1Biome(7 args), resolveFieldBiome, resolveFieldBiomeAt, resolveIslandBiome, temperature, humidity; withSeed; withRingChecker; reconfigure; attachTerrain; OVERLAY, LAND, DEFAULT_SEED, TEMP_SALT, HUMID_SALT; CODEC
   - uses: AeroBiomeRegistryCache, AeroNoise, BiomeOverlay, Layer1FlatGenerator, Layer1TerrainGenerator, PlateauTerrace
   - usedBy: AeroColumnModel, AeroRegistries, AeroSeedWorldGenerator, AeroWorldChunkGenerator, AeroWorldCommands, Layer1TerrainGenerator
- **BiomeOverlay** [biome] enum, 105L - Pure (no Minecraft) logic of the field biome map layers: WATER, PLATEAU, PEAKS, RIDGES, RIVERS. Parses the properties (default water,plateau,rivers; none or an empty value disables all; unknown values warn and are ignored), picks which terrain inputs are real (lazily, WATER does not compute erosion, ridge or plateau), resolves biomeLand (a listed biome is taken from the real map, otherwise the frozen-input result), adds river and frozen_river in land channels, and compares the two sources for biomeAt.
   - api: fromProperty; parse; parseLand; select; resolveWithLand; withRiver; compareSources; LAND_BIOMES; DEFAULT; nested record Inputs and interface Real
   - usedBy: AeroBiomeSource, AeroWorldCommands
- **BiomeOverlaySelfCheck** [selfcheck] class, 139L - Standalone `main` self-check (javac + java -ea) for BiomeOverlay: property parsing, none and default, lazy inputs, biomeLand resolution on a synthetic grid, rivers, source comparison. Not part of the mod runtime.
### worldgen/cache  - Island data/caches and key packing
- **BodyType** [data] enum, 6L - Enum METEORITE | PLANET for Layer 3 bodies; chosen 50/50 from the island centre in HighIslandGenerator.
   - usedBy: AeroColumnModel, AeroStructureCover, AeroWorldCommands, EndCityStructureMixin, HighIslandGenerator, IslandData, IslandVaultTrialGenerator
- **ChunkIslandCache** [cache] class, 75L - Shared bounded cache (4096 entries; Long2ObjectLinkedOpenHashMap + StampedLock) of island-centre lists keyed by (layerId, chunk). Eviction is by insertion order (a hit does not refresh the entry), so it is FIFO, not LRU. layerId: Lower 0, High 1, Upper 2.
   - api: get(layerId,cx,cz,factory); invalidate; size; release/releaseAll (no-ops)
   - usedBy: AeroWorldChunkGenerator, HighIslandGenerator, Layer2StructurePlacer, Layer2VaultTrialPlacer, Layer3VaultTrialPlacer, Layer4VaultTrialPlacer, LowerIslandGenerator, StructureSupportValidator, TerrainColumnSampler, UpperIslandGenerator
- **ChunkKey** [util] class, 17L - Packs (x,z) ints into one long (x high 32 bits) and back. Used everywhere a chunk or block XZ is a map key.
   - api: of(x,z); x(key); z(key)
   - usedBy: HUB, 15 referrers - grep the name
- **IslandCache** [cache] class, 70L - Thread-safe bounded cache of IslandData per island centre (default 512 entries, per layer generator instance). Evicts the oldest inserted entry (FIFO; hits do not refresh).
   - api: get(cx,cz,factory); invalidate
   - uses: ChunkKey, IslandData
   - usedBy: HighIslandGenerator, LowerIslandGenerator, UpperIslandGenerator
- **IslandData** [data] class, 101L - Immutable computed island properties: centre, bottomY/topY, radius, shape profile and noise, optional ellipsoid axes (Layer 3), BodyType, tentacle data (Layer 4). Computed once, then cached.
   - api: ctor overloads per layer; height(); centerY(); getEffectiveRadius()
   - uses: BodyType
   - usedBy: HUB, 14 referrers - grep the name
- **Layer1ColumnCache** [cache] class, 86L - Plain per-chunk holder of 256-column arrays (surfaceY, plateau flag taken from the same getHeight pass, caveTop, caveBottom, lush cave top and floor) plus the cenote Column profile per column for Layer 1 height, giant cave range and mountain cave. The lush arrays are filled in a second pass from the column and its four side neighbours (neighbours outside the chunk are read directly, only for columns above the mountain threshold). Layer1TerrainGenerator keeps a ring of 16 per thread (ThreadLocal, slot = chunkX and 3, chunkZ and 3, so a 4x4 chunk batch never collides) and re-initialises a slot only when its chunk differs; DH code creates its own instance per task. Saves recomputing the same noise across fillTerrain, cave decoration and buildSurface.
   - api: isForChunk; initForChunk(cx,cz,Layer1TerrainGenerator)
   - uses: AeroCenote, Layer1TerrainGenerator
   - usedBy: AeroColumnModel, AeroSeedWorldGenerator, Layer1TerrainGenerator

### worldgen/util  - ChunkWriter abstractions
- **ChunkAccessWriter** [util] class implements ChunkWriter, 26L - ChunkWriter over a ChunkAccess using setBlockState (side effects on heightmaps).
   - uses: ChunkWriter
   - usedBy: AeroWorldChunkGenerator, HighIslandGenerator, LowerIslandGenerator, UpperIslandGenerator
- **ChunkWriter** [util] interface, 8L - Minimal block read/write interface (world coordinates) that lets generators target a chunk or a LOD buffer.
   - api: setBlockState(wx,wy,wz,state); getBlockState
   - usedBy: AeroWorldChunkGenerator, ChunkAccessWriter, HighIslandGenerator, Layer1TerrainGenerator, LowerIslandGenerator, SectionDirectChunkWriter, UpperIslandGenerator
- **SectionDirectChunkWriter** [util] class implements ChunkWriter, 43L - ChunkWriter that writes straight into LevelChunkSection, bypassing heightmap and block-count side effects; safe for parallel worldgen.
   - uses: ChunkWriter
   - usedBy: AeroWorldChunkGenerator

### worldgen/noise  - Noise, island grid, island radial-profile shape
- **AeroNoise** [noise] class, 111L - Lightweight seeded Perlin-style gradient noise (permutation table, quintic fade) with 2D/3D evaluation and fBm; the noise primitive of all custom generators.
   - api: noise2D; noise3D; fbm2D; fbm3D
   - usedBy: AeroBiomeSource, AeroRiverNetwork, HighIslandGenerator, IslandShape, Layer1TerrainGenerator, LowerIslandGenerator, PlateauTerrace, UpperIslandGenerator
- **IslandPlacer** [noise] class, 337L - Deterministic seed-based island grid: one candidate per grid cell gated by spawnChance, neighbour push-apart to avoid overlap, archipelago centres (25% of cells when enabled) with 5-6 satellites 40-70 blocks away; neighbourhood queries return packed block-XZ centres (ChunkKey.of(blockX, blockZ)).
   - api: getIslandCentresForChunk(cx,cz,radius[,maxInfluence]); getCentreForCell; isArchipelagoCentre; getSatellitesForCentre; findArchipelagoCentreFor; NO_ISLAND
   - uses: ChunkKey
   - usedBy: AeroWorldCommands, EndCityStructureMixin, HighIslandGenerator, Layer2StructurePlacer, Layer2VaultTrialPlacer, LowerIslandGenerator, UpperIslandGenerator
- **IslandShape** [noise] class, 118L - Radial-profile helpers for Layer 2 island solids: per-island profile curve (linear/convex/concave/stepped) giving the radius at each height, with scaled edge noise; XZCache precompute for speed. Not a signed-distance function.
   - api: precomputeXZ; isSolid; isSurface; isSubsurface; getSurfaceY; computeProfile
   - uses: AeroNoise
   - usedBy: IslandVaultTrialGenerator, Layer2StructurePlacer, Layer2VaultTrialPlacer, LowerIslandGenerator

### worldgen/layer  - Per-layer terrain and island generators
- **AeroBiomeParitySelfCheck** [selfcheck] class, 144L - Standalone `main` self-check (java -ea from the repository root, JDK needed) for AeroBiomeSource: cuts the real static methods out of the source and compares the field map with the old inline formulas, then checks that the layer water changes only cells with continentality < 0. Not part of the mod runtime.
- **AeroCenote** [gen-layer1] record, 48L - Geometry of a jungle sinkhole (cenote): a sphere (centre, radius, waterY = height of the sphere centre) with its top cut off at 9/10 R above the centre, which leaves a round opening of radius about 0.44 R, plus one water source block level with the ground at a random hole edge column (spotX/spotZ, placed in buildSurface and flowed by chunk postprocess); the inner layer is a 1.5-block clay shell. `column(wx, wz)` returns a Column profile (clayLo, airLo, airHi, clayHi, waterY; airHi = OPEN above the opening) or null outside the shell. Pure, no Minecraft classes.
   - api: column(wx,wz); cutHeight; openingRadius2; OPEN; ABSENT; nested record Column
   - usedBy: AeroColumnModel, Layer1ColumnCache, Layer1TerrainGenerator
- **AeroCenoteSelfCheck** [selfcheck] class, 45L - Standalone `main` self-check (javac + java -ea) for AeroCenote: column profile vs per-block sphere formula, opening, ceiling and a watertight clay shell. Not part of the mod runtime.
- **AeroRiverNetwork** [gen-layer1] class, 197L - Pure function of seed and coordinates producing river channels, lake bowls, deep-lake mask and a valley allowance (cell/node graph draining to ocean). Only carves; water fill comes from Layer 1 sea fill. Channels meander inside each edge (MEANDER_AMP 32, MEANDER_LENGTH 220, zero at nodes), every headwater starts in a source lake and every chain ends in ocean or a sink lake. DEEP_LAKE_SHARE = 10% of sink lakes. Sample.valley is 0 at a river channel or lake shore and grows smoothly to 1 at most VALLEY_OUTER_MAX = 96 blocks from a channel (VALLEY_OUTER_MAX + MEANDER_AMP <= 0.2 x CELL so edges outside the 3x3 window cannot cause seams; lakes use a 5x5 window).
   - api: sample(wx,wz,cont) -> Sample(river,lake,deep,valley); deepLakeCentre(chunkX,chunkZ)
   - uses: AeroNoise
   - usedBy: Layer1TerrainGenerator
- **AeroRiverNetworkSelfCheck** [selfcheck] class, 94L - Standalone `main` self-check (javac + java -ea) for AeroRiverNetwork. Not part of the mod runtime.
- **AeroShoreSelfCheck** [selfcheck] class, 28L - Standalone `main` self-check (java Файл.java, no Minecraft) of the shore strip: under an ocean biome the relief is still above sea level, so the strip must be painted as beach. Formulas are copied from Layer1TerrainGenerator. Not part of the mod runtime.
- **HighIslandGenerator** [gen-layer] class, 608L - Layer 3 (Y 1000..1100, LAYER_ID 1): hollow meteorites and solid planets with three asteroid rings. IslandData via IslandPlacer. fillChunk has ChunkAccess and ChunkWriter overloads; ring helpers for LOD.
   - api: getIslandData; getIslandYBounds; getIslandRadius; fillChunk; getRingYRange; LAYER_MIN_Y/MAX_Y/ID
   - uses: AeroNoise, BodyType, ChunkAccessWriter, ChunkIslandCache, ChunkKey, ChunkWriter, IslandCache, IslandData, IslandPlacer, Layer3Settings
   - usedBy: AeroColumnModel, AeroSeedWorldGenerator, AeroStructureCover, AeroWorldChunkGenerator, AeroWorldCommands, EndCityStructureMixin, IslandVaultTrialGenerator, Layer3VaultTrialPlacer, LayerSpawnRestriction, StructureCategoryResolver, StructureSupportValidator, TerrainColumnSampler
- **Layer1FlatGenerator** [gen-layer1] class, 42L - Backward-compat wrapper around Layer1TerrainGenerator (surfaceHeight/topmostHeight) used by structure validation and biome source; setVanillaSource is a no-op.
   - api: getTerrainGenerator(); surfaceHeight; topmostHeight
   - uses: Layer1TerrainGenerator
   - usedBy: AeroBiomeSource, AeroWorldChunkGenerator, StructureCategoryResolver, StructureSupportValidator, TerrainColumnSampler
- **Layer1TerrainGenerator** [gen-layer1] class, 1124L - Layer 1 (Y -64..300, SEA_LEVEL 0): custom noise terrain (the PlainsLand mask lifts continentality and erosion, damps ridges and plateau and adds gentle hills; buildSurface paints wheat_fields as farmland with fully grown wheat on top) (continentality, erosion, ridges), river valleys (relief above Y 1 is scaled towards the water by Sample.valley; applied after the plateau and before the channel carve; rivers and lakes are carved at any height), ashen plateau canyons via PlateauTerrace, giant cave Y -50..-25, lush cave inside every mountain (column and its four side neighbours at surface Y >= LUSH_MIN_SURFACE 36: 2-block crust on top = surface block + one under it, then a moss block ceiling, air down to a terraced floor on Y 12..20 in 1-block steps, pools filled with water to LUSH_WATER_Y 15 over clay, dry terraces moss with grass/moss carpet/azalea, lily pads on water, cave vines with glow berries 1..9 long hanging from the moss; the air top is cut at the neighbour minimum so it never touches outside air; the geometry functions are shared with AeroColumnModel; grass, carpet, azalea and lily pads exist in real chunks only), jungle cenote (up to 64 candidates per 512-block cell (50% of cells, centre at least 32 from the cell edge, so cenotes are 64+ blocks apart), the first one in the jungle biome that passes the rim test wins, checked with the same noises and resolver as the biome source; a clay-lined sphere of radius 9..13 with its top cut off to leave an opening, sphere centre = water level = highest of the centre sample and 16 rim samples minus 9/10 R (the cut plane lies on the highest surface point, so the sphere replaces the earth above it), lake to the sphere centre, pointed dripstone hanging from the ceiling and sea pickles/seagrass on the floor in real chunks only; a candidate is skipped when the rim is under Y 2, the rim spread exceeds 1 (shaft wall above the clay is at most one surface layer), or the sphere shell would reach the giant cave (shell bottom must stay above CAVE_TOP_Y + 1), so cenotes stand on any flat jungle ground (no absolute height ceiling); in mountain jungle the lush cave is not cut within the sphere radius + 5, so the sphere stands as a stone pillar inside the cavity), bedrock, deep-lake dig to DEEP_LAKE_FLOOR_Y -50, surface block selection (strata/badlands/stonesky bands). Biome-aware buildSurface (on lush columns the layers under the top block are limited to the crust). Nested records SurfaceBlocks, BiomeSurfaceInfo.
   - api: getHeight/getTopmostHeight(wx,wz); getHeight(wx,wz,plateauOut) also reports the plateau flag from the same pass; fillTerrain(ChunkWriter,cx,cz); buildSurface(chunk,biomeFn); isDeepLake; getDeepLakeCentre; getContinentality/getErosion; getRidgeStrength; isRiverChannel; cenoteAt/cenoteColumn/cenoteBuffer; computeCaveTop/Bottom; lush cave geometry (static lushAirTopFromMin, lushIsWet; per column lushAirTop, lushFloorY, lushVineLength; constants LUSH_NONE, LUSH_MIN_SURFACE, LUSH_CRUST, LUSH_WATER_Y, BS_VINE_PLANT_BERRIES); getPlateauMask
   - uses: AeroBiomeSource, AeroCenote, AeroNoise, AeroRiverNetwork, AeroWorldChunkGenerator, ChunkWriter, Layer1ColumnCache, PlateauTerrace
   - usedBy: AeroBiomeSource, AeroColumnModel, AeroSeedWorldGenerator, AeroTreeCover, AeroWorldChunkGenerator, AncientCityIslandSupportPlacer, DeepLakeMonumentPlacement, Layer1ColumnCache, Layer1FlatGenerator, OceanMonumentBuildingMixin, OceanMonumentStructureMixin, StructureSupportValidator
- **Layer2StructurePlacer** [gen-layer] class, 67L - During chunk fill enqueues `physical_structures:tank21` at the centre of every standalone Layer 2 island (archipelago centres and satellites are skipped) whose tier (Layer2VaultTrialPlacer.pickTierStatic) is RICH, via AeroWorld.structureScheduler.
   - api: placeForChunk(chunk, LowerIslandGenerator, RandomSource)
   - uses: AeroWorld, ChunkIslandCache, ChunkKey, IslandPlacer, IslandShape, Layer2VaultTrialPlacer, LowerIslandGenerator, VaultTrialSpawnTier
   - usedBy: AeroWorldChunkGenerator
- **LowerIslandGenerator** [gen-layer] class implements LowerIslandGeneratorAccess, 768L - Layer 2 (Y 400..500, LAYER_ID 0): cone islands with 4 profiles and noise-deformed edge, archipelagos (centre + satellites), rim trees (oak/birch), stalactites, bridges between neighbours. Implements LowerIslandGeneratorAccess. Real-chunk bridges are placed by a private fillBridges; LOD uses the public collectBridgeBlocks and sampleTreeColumn (own tree noise, not AeroTreeCover rules).
   - api: getIslandData; fillChunk; placeTreesInRegion; clearVanillaVegetationInCentralZone; getPlacer(); getShape(); releaseChunkCache; LOD: collectBridgeBlocks(wx,wz,centres,BridgeBlockSink), sampleTreeColumn(x,z,data,topY), getDeformedBottomY, getCachedIslandCentresForChunk
   - uses: AeroNoise, AeroTreeCover, ChunkAccessWriter, ChunkIslandCache, ChunkKey, ChunkWriter, IslandCache, IslandData, IslandPlacer, IslandShape, Layer2Settings, LowerIslandGeneratorAccess
   - usedBy: AeroColumnModel, AeroSeedWorldGenerator, AeroWorldChunkGenerator, AeroWorldCommands, Layer2StructurePlacer, Layer2VaultTrialPlacer, StructureCategoryResolver, StructureSupportValidator, TerrainColumnSampler
- **LowerIslandGeneratorAccess** [data] interface, 5L - Narrow interface exposing only worldSeed() of lower islands (used for deterministic tier predicates without full generator).
   - api: worldSeed()
   - usedBy: LowerIslandGenerator
- **PlainsLand** [gen-layer1] class, 36L - Pure math (no MC) for the plains landmass: `mask` (3-octave noise at 0.00035 through smoothstep 0.06..0.18, about 20% of the map at >= BIOME_MASK 0.60), `wheat` (noise split of that land into plains and wheat_fields), `lift` (raises a value towards a target by the mask). Layer1TerrainGenerator lifts continentality to CONT and erosion to EROSION by the mask, scales the ridge by 1 - mask, keeps the plateau gate closed and adds HILL_LIFT + macro * HILL_AMP to the land height; AeroBiomeSource.resolveFieldBiomeAt turns dry land at mask >= BIOME_MASK into `plains` or `wheat_fields`.
   - api: mask; wheat; lift; CONT; EROSION; BIOME_MASK; HILL_LIFT; HILL_AMP
   - usedBy: AeroBiomeSource, Layer1TerrainGenerator
- **PlainsLandSelfCheck** [selfcheck] class, 36L - Standalone `main` self-check (javac + java -ea, AeroNoise and PlateauTerrace needed) for PlainsLand: land share 12..35% and wheat share 30..70% on three seeds, lift identities. Not part of the mod runtime.
- **PlateauTerrace** [gen-layer1] class, 132L - Pure math (no MC) for the ashen_plateau biome: blob mask, uplift, terracing, canyon/gully/pillar/bridge shaping. Shared by terrain height and biome selection so both agree. FLOOR_Y 8.
   - api: mask; core; gully; pillar; bridge; column; terrace; hasBridgeVoid
   - uses: AeroNoise
   - usedBy: AeroBiomeSource, Layer1TerrainGenerator
- **PlateauTerraceSelfCheck** [selfcheck] class, 127L - Standalone `main` self-check (javac + java -ea) for PlateauTerrace. Not part of the mod runtime.
- **UpperIslandGenerator** [gen-layer] class, 420L - Layer 4 (Y 1900..2031, LAYER_ID 2): jellyfish islands (dome plus 10 tentacles 90-120 long, hanging below LAYER_MIN_Y). Per-island data in IslandCache; XZ caches for cap and tentacles.
   - api: getIslandData; fillChunk; getCachedIslandCentresForChunk; getSearchRadius; getPlacer(); releaseChunkCache
   - uses: AeroNoise, ChunkAccessWriter, ChunkIslandCache, ChunkKey, ChunkWriter, IslandCache, IslandData, IslandPlacer, Layer4Settings
   - usedBy: AeroColumnModel, AeroSeedWorldGenerator, AeroWorldChunkGenerator, AeroWorldCommands, IslandVaultTrialGenerator, Layer4VaultTrialPlacer, LayerSpawnRestriction, StructureCategoryResolver, StructureSupportValidator, TerrainColumnSampler

### worldgen/carver  - Carvers (unwired)
- **SinkholeCarver** [gen-layer1] class, 179L - Karst sinkhole carving directly on a ChunkAccess. UNWIRED: no code calls it (a comment in AeroWorldChunkGenerator.applyCarvers mentions it, but vanilla carvers are simply disabled there).
   - api: carveChunk(ChunkAccess, long seed, HeightSampler)
   - usedBy: NONE (unreferenced)

### worldgen/feature  - Post-decoration filters
- **Layer1OreFilter** [gen-layer1] class, 64L - Post-decoration filter run once per chunk in applyBiomeDecoration: removes ores that leaked from vanilla decoration (all custom layers generate none).
   - api: applyToChunk(ChunkAccess)
   - usedBy: AeroWorldChunkGenerator

### worldgen/feature/vault  - Vault / trial spawner placement
- **IslandVaultTrialCache** [vault] class, 65L - Per-layer progress cache so vault/trial-spawner counts per island are completed across the several chunks an island spans.
   - api: getOrCreate(layerId,cx,cz,vaultCount,trialCount); release; Progress
   - usedBy: AeroWorldChunkGenerator, IslandVaultTrialGenerator, Layer2VaultTrialPlacer, Layer3VaultTrialPlacer, Layer4VaultTrialPlacer
- **IslandVaultTrialGenerator** [vault] class, 453L - Layer-agnostic placement of Vault and Trial Spawner blocks inside island bodies; three entry points by island shape.
   - api: placeForIsland (cone); placeForEllipsoidIsland (Layer 3); placeForJellyfishIsland (Layer 4)
   - uses: BodyType, HighIslandGenerator, IslandData, IslandShape, IslandVaultTrialCache, UpperIslandGenerator, VaultTrialLootConfig, VaultTrialSpawnTier
   - usedBy: Layer2VaultTrialPlacer, Layer3VaultTrialPlacer, Layer4VaultTrialPlacer
- **Layer2VaultTrialPlacer** [vault] class, 146L - Layer 2 entry for vault/trial generation. Tier by role: archipelago centre MEDIUM; satellite POOR and only 25% of satellites get a vault/trial; standalone islands POOR 50% / MEDIUM 35% / RICH 15% by seeded hash (pickTierStatic). Uses the Layer 2 loot config.
   - api: placeForChunk; archipelagoCentreTier(); satelliteTier(); pickTierStatic
   - uses: ChunkIslandCache, ChunkKey, IslandData, IslandPlacer, IslandShape, IslandVaultTrialCache, IslandVaultTrialGenerator, LowerIslandGenerator, VaultTrialLootConfig, VaultTrialSpawnTier
   - usedBy: AeroWorldChunkGenerator, AeroWorldCommands, Layer2StructurePlacer
- **Layer3VaultTrialPlacer** [vault] class, 99L - Layer 3 entry for vault/trial generation (ellipsoid bodies); mirrors Layer2VaultTrialPlacer.
   - api: placeForChunk
   - uses: ChunkIslandCache, ChunkKey, HighIslandGenerator, IslandData, IslandVaultTrialCache, IslandVaultTrialGenerator, VaultTrialLootConfig, VaultTrialSpawnTier
   - usedBy: AeroWorldChunkGenerator
- **Layer4VaultTrialPlacer** [vault] class, 99L - Layer 4 entry for vault/trial generation (jellyfish islands); mirrors Layer3VaultTrialPlacer.
   - api: placeForChunk
   - uses: ChunkIslandCache, ChunkKey, IslandData, IslandVaultTrialCache, IslandVaultTrialGenerator, UpperIslandGenerator, VaultTrialLootConfig, VaultTrialSpawnTier
   - usedBy: AeroWorldChunkGenerator
- **VaultTrialLootConfig** [vault] record, 56L - Record of loot table ids (vault normal/ominous, trial normal/ominous) plus spawn potentials for one layer profile; constants LAYER_2, LAYER_3, LAYER_4. Loot tables live under data/aeroworld/loot_table/gameplay/layerN/.
   - usedBy: IslandVaultTrialGenerator, Layer2VaultTrialPlacer, Layer3VaultTrialPlacer, Layer4VaultTrialPlacer
- **VaultTrialSpawnTier** [vault] enum, 26L - Enum POOR(1 vault,1 spawner), MEDIUM(2,3), RICH(3,5): vault and trial-spawner counts per island. Standalone RICH Layer 2 islands also receive the tank structure.
   - api: vaultCount(); trialSpawnerCount()
   - usedBy: AeroWorldCommands, IslandVaultTrialGenerator, Layer2StructurePlacer, Layer2VaultTrialPlacer, Layer3VaultTrialPlacer, Layer4VaultTrialPlacer

### worldgen/structure  - Structure start validation + support platforms
- **AncientCityIslandSupportPlacer** [structure-gen] class, 120L - Builds a stepped stone platform under ancient cities so they do not hang in the Layer 1 cave void.
   - api: placeSupportForChunk(WorldGenLevel, ChunkAccess)
   - uses: Layer1TerrainGenerator
   - usedBy: AeroWorldChunkGenerator
- **DeepLakeMonumentPlacement** [structure-gen] class extends StructurePlacement, 51L - Custom StructurePlacement `aeroworld:deep_lake_monument`: one start per deep lake, only in the lake-centre chunk where the floor is flat at DEEP_LAKE_FLOOR_Y.
   - api: isPlacementChunk; CODEC; registered in AeroRegistries
   - uses: AeroRegistries, AeroWorldChunkGenerator, Layer1TerrainGenerator
   - usedBy: AeroRegistries, OceanMonumentBuildingMixin, OceanMonumentStructureMixin
- **StructureCategory** [structure-gen] enum, 19L - Enum SURFACE, ISLAND, UNDERGROUND, WATER, SKY_FLOATING, DENY: selects the validation mode (solid ground / layer-bounds checks).
   - api: requiresSolidGround(); requiresLayerBoundsCheck()
   - usedBy: StructureCategoryResolver, StructureSupportValidator, ValidationResult
- **StructureCategoryResolver** [structure-gen] class, 130L - Maps a structure ResourceLocation (and Y / actual layer) to a StructureCategory via deny list, whitelist, underground and water token rules.
   - api: resolve; resolveForY; resolveForActualLayer; isIslandLayerY; isVoidGapY
   - uses: HighIslandGenerator, Layer1FlatGenerator, LowerIslandGenerator, StructureCategory, UpperIslandGenerator
   - usedBy: StructureSupportValidator
- **StructureSoleYSelfCheck** [selfcheck] class, 12L - Self-check for StructureSupportValidator.medianOf; run from IDE with -ea (class pulls MC).
- **StructureSupportValidator** [structure-gen] class, 367L - Validates vanilla structure starts against custom terrain so villages etc. do not float in gaps; samples support grid, takes median sole Y, logs rejections, and erases rejected structures afterwards (postPlacementCleanup).
   - api: validate(id,start,heightSampler) -> ValidationResult; postPlacementCleanup(region,chunk,...); medianOf
   - uses: ChunkIslandCache, HighIslandGenerator, Layer1FlatGenerator, Layer1TerrainGenerator, LowerIslandGenerator, StructureCategory, StructureCategoryResolver, SupportSample, TerrainColumnSampler, UpperIslandGenerator, ValidationResult
   - usedBy: AeroWorldChunkGenerator, TerrainColumnSampler
- **SupportSample** [structure-gen] record, 3L - Record (x,z) of a failed support probe point, for diagnostics.
   - usedBy: StructureSupportValidator, ValidationResult
- **TerrainColumnSampler** [structure-gen] class, 420L - Answers solidity/water/island-top questions per XZ without reading blocks (chunks may be unloaded), using Layer 1-4 generator math and island caches. SAMPLE_GRID_STEP 8.
   - api: groundHeightAt; hasSolidBelow; isWaterCoveredAt; getIslandTopY; hasCollision; resolveActualLayer
   - uses: ChunkIslandCache, ChunkKey, HighIslandGenerator, IslandData, Layer1FlatGenerator, LowerIslandGenerator, StructureSupportValidator, UpperIslandGenerator
   - usedBy: StructureSupportValidator
- **ValidationResult** [structure-gen] class, 120L - Outcome of structure validation: accepted/denied/void-gap/insufficient-support/sky-floating/water, with bounds and the grid points (SupportSample records) that failed the support check.
   - api: static factories accepted/denied/voidGap/...; isAccepted()
   - uses: StructureCategory, SupportSample
   - usedBy: AeroWorldChunkGenerator, StructureSupportValidator

### worldgen/column  - Analytic column model for LOD + helpers
- **AeroColumnModel** [lod-core] class, 525L - Analytic vertical-column model of all four layers: buildSpans(x,z,minY,levelMax,...) returns a bottom-to-top Span list (state, optional biome). Single source of truth for DH LOD generation and for validation against the real generator. Layer 1: stone/strata/surface layers (depth 3, stony/karst/strata 8, badlands 15), giant cave split with deep_dark biome below, mountain lush cave columns (crust, moss ceiling, one representative cave vine span, terraced floor, pool water; same geometry as Layer1TerrainGenerator; no grass, carpet, azalea or lily pads), trees (not on plateau), ocean fill with kelp/seagrass and ice; Layer 2: island columns, trees, bridges; Layer 3: ellipsoid bodies, planet rings, meteorite cavities, planet End City column; Layer 4: dome cap and tentacle ranges. Adjacent same-state same-biome spans are merged.
   - api: record Span; buildSpans(...) overloads; mergeSpans; getBaseHeight (used by AeroWorldChunkGenerator.getBaseHeight)
   - uses: AeroBiomeSource, AeroCenote, AeroStructureCover, AeroTreeCover, BodyType, ChunkKey, HighIslandGenerator, IslandData, Layer1ColumnCache, Layer1TerrainGenerator, LowerIslandGenerator, UpperIslandGenerator
   - usedBy: AeroColumnWriter, AeroSeedGenValidation, AeroSeedWorldGenerator, AeroStructureMarkers, AeroWorldChunkGenerator, AeroWorldCommands
- **AeroColumnWriter** [lod-dh] class, 171L - Converts AeroColumnModel spans into DH DhApiTerrainDataPoint lists (top to bottom, gaps filled with air, sky light 14 below water/ice and 15 elsewhere) with cached block/biome wrappers; biome falls back to aeroworld:plains.
   - api: toDataPoints(spans,minY,maxY[,yOffset]); getBlockStateWrapper; getBiomeWrapper
   - uses: AeroColumnModel
   - usedBy: AeroSeedWorldGenerator
- **AeroStructureCover** [lod-core] class, 70L - Analytic structure coverage for LOD (Layer 3 planet End Cities only): sampleLayer3PlanetStructure gives a 9x9 end-stone-brick base (5 high) with a 3x3 purpur tower to +36 above the planet ellipsoid top plus clearance. Constants must match EndCityStructureMixin (END_CITY_CLEARANCE). solve/Kind (NONE | END_CITY) have no production caller.
   - api: solve(chunkX,chunkZ,HighIslandGenerator) -> Kind; sampleLayer3PlanetStructure(...)
   - uses: BodyType, ChunkKey, HighIslandGenerator, IslandData
   - usedBy: AeroColumnModel
- **AeroTreeCover** [lod-core] class, 242L - Analytic tree trunk/canopy spans for LOD, deterministic from seed; no vanilla feature pipeline. sampleLayer1 applies per-biome rules (4x4-block cells, one tree per cell, SPHERE/CONE/FLAT canopy) on Layer 1 only; Layer 2 builds its own TreeSpans in LowerIslandGenerator.sampleTreeColumn.
   - api: getRuleForBiome; sampleLayer1(...); records AeroTreeShape, Rule, TreeSpans
   - uses: Layer1TerrainGenerator
   - usedBy: AeroColumnModel, LowerIslandGenerator
- **SliceVote** [lod-core] class, 137L - Pure-Java merge of several vertical columns into one by Y-slice voting (air ignored, most frequent solid wins), same scheme as DH 2x2 merge; optional quorumBelow makes slices under that Y solid only when at least half of the columns are solid (median top instead of max). Also `quantizeTop` rounds the ground top down to a multiple of the quantum (fewer 1-block steps on far LOD) and `unifyGround`, which paints the ground top block with the material of most samples instead of the top slice. Also `carve` for overwriting a Y range. No MC types.
   - api: carve(segs,lo,hi,fill); vote(cols,key,empty)
   - usedBy: AeroSeedWorldGenerator, AeroStructureMarkers
- **SliceVoteSelfCheck** [selfcheck] class, 78L - Standalone `main` self-check (javac + java -ea) for SliceVote. Not part of the mod runtime.

### worldgen/dh  - Distant Horizons integration, caches, limits, diagnostics
- **AeroAdjReadStats** [dh-diag] class, 71L - Measures adjacent-section reads (getAdjForDirection): total time, repo query time, no-row cases, repeats. -Daeroworld.dhPoolStats.
   - api: firstHit; record(...); drain
   - usedBy: AdjReadStatsMixin, AeroThroughputLimits
- **AeroAdjReadStatsSelfCheck** [selfcheck] class, 27L - Standalone `main` self-check (javac + java -ea) for AeroAdjReadStats. Not part of the mod runtime.
- **AeroAdjacencyCache** [dh-cache] class, 354L - Refcounted LRU+TTL cache (default 512 entries, 10 s TTL) of FullDataSourceV2 sections loaded through a supplier; empty sources are not cached. Used by StandInTerrainMixin to load parent sections when building stand-in terrain; invalidated by SqliteTuningMixin. Controlled by AeroWorldConfig adjacency keys and dhOverrideEnabled.
   - api: static get(pos, loader) -> Entry; Entry.get()/release()/close(); invalidate; clear; size; logSummary
   - uses: AeroWorldConfig
   - usedBy: LodRenderSectionAdjDiagMixin, SqliteTuningMixin, StandInTerrainMixin
- **AeroCascadeLeaf** [dh-exp] class, 82L - Experiment (default OFF, -Daeroworld.dhCascadeLeafRadius=0): skip pushing coarse-section data down into detail-6 leaves far from the player, with re-arm when the player approaches. UNWIRED: no production caller (only its self-check).
   - api: setTarget(x,z); skip(detail,minX,minZ,width); rearmDue; shouldSkip(...)
   - usedBy: NONE (unreferenced)
- **AeroCoarseSampleSelfCheck** [selfcheck] class, 186L - Standalone `main` self-check (javac + java -ea, only AeroNoise needed) of coarse-column top sampling on a copy of the mountain relief: compares max (old), median (SliceVote quorum), mean and corner lattice by neighbour height step, bias to a dense reference and jitter under a half-column grid shift, plus the share of neighbouring columns with different height with and without rounding the top to even. Not part of the mod runtime.
- **AeroCascadeLeafSelfCheck** [selfcheck] class, 37L - Standalone `main` self-check (javac + java -ea) for AeroCascadeLeaf. Not part of the mod runtime.
- **AeroCompleteSectionCache** [dh-cache] class, 135L - Bounded map (default 65536, config completeSectionCacheSize; the oldest confirmation is evicted, hits do not refresh) of positions confirmed fully generated, so getPositionsToRetrieve skips repeated quad-tree status scans. Active only when completeSectionCacheEnabled and dhOverrideEnabled are on. Hit/miss counters.
   - api: isConfirmedComplete; markComplete; invalidate; clear; logSummary
   - uses: AeroWorldConfig
   - usedBy: CompleteSectionCacheMixin, SqliteTuningMixin
- **AeroExecutorSampler** [dh-diag] class, 93L - Package-private. Daemon thread started once (by AeroThroughputLimits when dhPoolStats is on) that samples the DH world-generation, update-propagator, render-loading, file-handler and chunk-to-LOD-builder executors every second into AeroPoolStats, together with the integrated server tick times, JVM garbage collection time and CPU load.
   - api: startOnce()
   - uses: AeroPoolStats
   - usedBy: AeroThroughputLimits
- **AeroFastDistantTerrain** [dh-core] class, 46L - Per-layer detail-level thresholds (defaults Layer 2/3/4 = 7/6/6 from DhOverrideSettings): at or above the threshold AeroSeedWorldGenerator drops that layer's generator from the LOD column entirely; also the sub-sample counts per detail level (1: 6, 2: 5, 3: 4, else 3). Global on/off toggled by /aeroworld DHopt.
   - api: setEnabled/isEnabled; isLayerNCoarse(detail); subsamplesForDetailLevel
   - uses: DhOverrideSettings
   - usedBy: AeroSeedWorldGenerator, AeroWorldCommands
- **AeroGenStageStats** [dh-diag] class, 73L - Measurement only, no MC/DH: nanosecond counters per real-chunk stage (biomes, structs, noise, surface, vanilla, cleanup, ore, tail from the generator; ring, light, hmap, direct, batch, lodbuild from the DH probes) with start/lap/end helpers that cost nothing when the flag is off; direct and batch wrap other stages and are left out of the share. drain prints n, rate, threads, average ms and share per stage as the genstages log line and ignores a repeated call within 5 seconds (SeedGen is bound to two dimensions, so an idle second report follows the first). -Daeroworld.dhPoolStats.
   - api: start(); lap(stage,t); end(stage,t); drain
   - usedBy: AeroLeanRing, AeroThroughputLimits, AeroWorldChunkGenerator
- **AeroGenStageStatsSelfCheck** [selfcheck] class, 46L - Standalone `main` self-check (javac + java -ea) for AeroGenStageStats. Not part of the mod runtime.
- **AeroHybridStats** [dh-diag] class, 277L - Counters logged every 30 s; -Daeroworld.dhstats=false disables. In production only CanQueueStatsMixin feeds it (queue gate, unsaved and remaining counts, and only when dhStatsMixins is on); the section-branch, analytic/real timing and stuck-probe hooks have no caller, and QueueOrderStatsMixin/RegenGateStatsMixin (the other feeders) are not registered.
   - api: onSection; onRegenGate; onCanQueue; onUnsaved; onRemaining; enums Branch, RegenGate, QueueGate
   - usedBy: CanQueueStatsMixin, QueueOrderStatsMixin, RegenGateStatsMixin
- **AeroHybridStatsSelfCheck** [selfcheck] class, 50L - Standalone `main` self-check (javac + java -ea) for AeroHybridStats. Not part of the mod runtime.
- **AeroLeanRing** [dh-exp] class, 37L - Experiment (-Daeroworld.dhLeanRing=true, off by default): DH real chunk generation builds a 20x20 square of empty chunks around each 4x4 batch (384 of them only so that structure references can read empty start maps), each with all 131 sections. While LeanRingMixin marks the creation of such a ring chunk, height() returns a one-section accessor with the world's minimum build height, so the chunk stays empty but costs one section. Valid only with dhBorder 0. Also keeps the per-thread start times for the DH stage probes (ring, light, hmap, direct, batch, lodbuild) written into AeroGenStageStats (dhPoolStats).
   - api: begin(stage); end(stage); reset(); height(level)
   - uses: AeroGenStageStats
   - usedBy: LeanRingMixin
- **AeroLeafLedger** [dh-core] class, 65L - Persistent set (8-byte keys, append-only file <world>/data/aeroworld_dh_leaves_<dim>.bin, flushed every 64 adds) of detail-0 sections already given analytic data, so a repeat request is treated as phase 2 (real chunk gen) even after restart. Used only with -Daeroworld.dhTwoPhase.
   - api: contains(key); add(key); key(lodX,lodZ)
   - usedBy: AeroSeedWorldGenerator
- **AeroLeafLedgerSelfCheck** [selfcheck] class, 31L - Standalone `main` self-check (javac + java -ea) for AeroLeafLedger. Not part of the mod runtime.
- **AeroLeafSlots** [dh-core] class, 25L - Package-private atomic counter limiting concurrent real-leaf (chunk-gen) tasks; cap 0 = unlimited.
   - api: tryAcquire(cap); release(); get()
   - usedBy: AeroThroughputLimits
- **AeroLeafSlotsSelfCheck** [selfcheck] class, 25L - Standalone `main` self-check (javac + java -ea) for AeroLeafSlots. Not part of the mod runtime.
- **AeroPlayerAnchors** [dh-core] class, 47L - Every 20 game ticks of each ServerLevel, snapshots packed player block XZ per dimension for DH worker threads (reading ServerLevel.players() off-thread is unsafe). nearestChebyshev and isWithin (square box) are used by AeroSeedWorldGenerator to decide which leaves get real chunks.
   - api: onLevelTick; nearestChebyshev(dim,x,z); isWithin(dim,x,z,radius)
   - usedBy: AeroSeedWorldGenerator, AeroWorld
- **AeroPoolStats** [dh-diag] class, 203L - Package-private, one instance per AeroThroughputLimits. Measures DH pool task wait/body/after-body times per detail level and receives the AeroExecutorSampler pool samples (a window without analytic tasks still reports the pool occupancy, so real-leaf phases are visible) and server health samples (tick average and p99 against the DH unhealthy thresholds, GC time, CPU); on with -Daeroworld.dhPoolStats=true.
   - api: wrap(Executor,detail,submitNs,body); sample(...); record; drain
   - usedBy: AeroExecutorSampler, AeroThroughputLimits
- **AeroPoolStatsSelfCheck** [selfcheck] class, 70L - Standalone `main` self-check (javac + java -ea) for AeroPoolStats. Not part of the mod runtime.
- **AeroPropStats** [dh-diag] class, 81L - Measures DH propagator tasks (kind 0 up / 1 down, per detail), wait/run times and repeat share. -Daeroworld.dhPoolStats.
   - api: notePending(pos,detail); wrap(kind,task); drain
   - usedBy: AeroThroughputLimits, PropagateStatsMixin
- **AeroPropStatsSelfCheck** [selfcheck] class, 27L - Standalone `main` self-check (javac + java -ea) for AeroPropStats. Not part of the mod runtime.
- **AeroReloadCoalescer** [dh-core] class, 67L - Holds DH quad-tree reload requests until the section has been quiet. Per position it keeps the first and last trigger time; releaseReady hands a position on once QUIET_MS passed since its last trigger, or once HOLD_MS passed since its first trigger (forced). Static counters (held, absorbed, released, forced, bypassed) feed the `ReloadCoalesce:` log line. Flags: -Daeroworld.dhReloadQuietMs (default 2500; 0 = off and ReloadCoalesceMixin is not applied), dhReloadHoldMs (default 8000, never below quiet), dhReloadExemptBelowDetail (default 7: sections with a lower detail level bypass the delay).
   - api: QUIET_MS; HOLD_MS; EXEMPT_BELOW_DETAIL; ENABLED; trigger(pos,nowNs); releaseReady(nowNs,sink); noteBypass(); pendingCount(); drainStats(elapsedSec)
   - usedBy: AeroThroughputLimits, ReloadCoalesceMixin
- **AeroReloadCoalescerSelfCheck** [selfcheck] class, 41L - Standalone `main` self-check (javac + java -ea) for AeroReloadCoalescer. Not part of the mod runtime.
- **AeroReloadStats** [dh-diag] class, 89L - Measures DH section reloads when -Daeroworld.dhPoolStats=true: per detail level the number of reload triggers (a trigger and its four neighbours), share of first triggers and of repeats within 2.5 s, and rebuilds started or failed to start; gap histograms (<0.1 s, <1 s, <2.5 s, <8 s) between repeats of the same section. The per-position maps are cleared at 1,000,000 keys. Logged as the `Reload:` line.
   - api: noteTrigger(detail,pos,nowNs); noteRebuild(detail,pos,nowNs,started); drain(elapsedSec)
   - usedBy: AeroThroughputLimits, ReloadStatsMixin
- **AeroReloadStatsSelfCheck** [selfcheck] class, 29L - Standalone `main` self-check (javac + java -ea) for AeroReloadStats. Not part of the mod runtime.
- **AeroSeedGenValidation** [dh-core] class, 135L - Dev validation: for N random XZ within +-100000 compares block by block AeroColumnModel.buildSpans (sampleBiomes off) with AeroWorldChunkGenerator.getBaseColumn over the full height, logging the first 20 mismatching columns; also compares the per-quart-cell biome record of AeroBiomeSource (columnBiomes) with the direct layer 1 and island biome formulas over 8 columns, twice (fill, then cache hit); backs `/aeroworld validateSeedGen`.
   - api: runValidation(ctx,sampleCount)
   - uses: AeroBiomeSource, AeroColumnModel, AeroWorldChunkGenerator
   - usedBy: AeroWorldCommands
- **AeroSeedWorldGenBinding** [dh-core] class extends DhApiLevelLoadEvent, 125L - Registers AeroSeedWorldGenerator with Distant Horizons on DhApiLevelLoadEvent. With -Daeroworld.dhOff nothing is bound. On each level load it first applies the configured extended render distance and horizontal quality, then stands down (stock DH generator stays) unless the level is a ServerLevel whose generator is AeroWorldChunkGenerator and both the client config and the world's dh_override setting are enabled; otherwise it seeds the generator and registers the override.
   - api: registerIfDhPresent()
   - uses: AeroSeedWorldGenerator, AeroWorldChunkGenerator, AeroWorldConfig
   - usedBy: AeroWorld
- **AeroSeedWorldGenerator** [dh-core] class implements IDhApiWorldGenerator, 359L - IDhApiWorldGenerator override with a hybrid strategy. Leaves (detail 0) within realChunkRadius+32 blocks of a player (when DH chunk generation is enabled and mode is not PRE_EXISTING_ONLY) use DH's real chunk generator in single-phase mode (default; capped by REAL_LEAF_CAP, analytic fallback if declined), or with dhTwoPhase an analytic SURFACE pass first and real generation on the repeat request (AeroLeafLedger). Everything else is analytic from AeroColumnModel with detail-based sub-sampling (buildDominantSpans + SliceVote, quorum below Layer 1 MAX_Y so the coarse ground top is a median; from detail 4 the land top is rounded down to even and its top block takes the majority material), structure markers, AeroFastDistantTerrain coarse layers; FEATURES step for detail 0, SURFACE otherwise.
   - api: generateLod(...); generateApiChunks(...); buildDominantSpans(...); getReturnType; close
   - uses: AeroBiomeSource, AeroColumnModel, AeroColumnWriter, AeroFastDistantTerrain, AeroLeafLedger, AeroPlayerAnchors, AeroStructureMarkers, AeroThroughputLimits, AeroWorldChunkGenerator, AeroWorldConfig, HighIslandGenerator, Layer1ColumnCache, Layer1TerrainGenerator, LowerIslandGenerator, SliceVote, UpperIslandGenerator
   - usedBy: AeroSeedWorldGenBinding, AeroWorldCommands
- **AeroStructureIcon** [dh-core] class, 114L - Voxel miniature of a structure from ASCII layer schemas; MC-independent; mapping char->block in AeroStructureMarkers. shownOnLod excludes mineshafts, ancient city, trial chambers, buried treasure, fortress, stronghold and end city.
   - api: forPath(path); of(layers...); column(u,v) -> List<Seg>; shownOnLod(path)
   - usedBy: AeroStructureMarkers
- **AeroStructureIconSelfCheck** [selfcheck] class, 40L - Standalone `main` self-check (javac + java -ea) for AeroStructureIcon. Not part of the mod runtime.
- **AeroStructureMarkers** [dh-core] class, 203L - Places tiny structure icons (details 0..5) on analytic LOD: for structure sets with random-spread placement and an icon, it finds start chunks per 32x32-chunk cell (cached) and trial-generates each through the real generator's createStructures on a throwaway ProtoChunk; the icon is carved above the host surface and nearby trees are cleared. Unknown structures get a coloured spire. Disabled until restart if trial generation fails. Flag -Daeroworld.dhStructures=false disables.
   - api: forSection(baseX,baseZ,width,step) -> Map<Integer,Placed>; apply(spans,placed,maxY); records Marker, Placed
   - uses: AeroColumnModel, AeroStructureIcon, AeroWorldChunkGenerator, SliceVote
   - usedBy: AeroSeedWorldGenerator
- **AeroThroughputLimits** [dh-core] class, 284L - Central DH tuning hub: static constants from the dh flags (TWO_PHASE, REAL_LEAF_CAP, RENDER_LOADER_PRIORITY 1..10 default 6, WORLD_GEN_BORDER 0..8, SAVE_DELAY_MS 250..30000 default 1000), constants (SQLITE_SYNC "NORMAL", QUEUE_SCALE 4, IN_FLIGHT_SCALE 4, SECTIONS_PER_CHUNK 131), real radius / render yield from config; per-generator instance owns the real-leaf slots, throughput logging (Throughput, Pool, genstages, Prop, AdjRead, Reload and ReloadCoalesce lines; all but the first two only when their stats are enabled) and pool-stats wrappers, and the static gate diagnostics (RenderYieldGate/BacklogGate every 5 s). The [Environment] log line includes the reload quiet/hold/exempt settings. Consumed by most DH mixins. inFlightScale, queueScale and renderYieldLimit double or multiply (by 8 for the render yield) the DH backlog limits while GenOptState.active.
   - api: realRadiusBlocks(); renderYieldQueue(); distantHorizonsThreadCount(); trackRealLeaf; startRealLeaf(cap,start); timedExecutor; recordAnalyticTask; recordChunksGenerated
   - uses: AeroAdjReadStats, AeroExecutorSampler, AeroGenStageStats, AeroLeafSlots, AeroPoolStats, AeroPropStats, AeroReloadCoalescer, AeroReloadStats, AeroWorldConfig
   - usedBy: AeroSeedWorldGenerator, BatchGenerationEnvironmentNeoforgeMixin, GeneratorBusyMixin, LodQuadTreeRealRadiusMixin, RenderLoaderPriorityMixin, RetrievalQueueLimitMixin, SaveDelayMixin, SqliteTuningMixin, WorldGenSpeedGateMixin, WorldGenUtilRegenRadiusMixin

### mixin/structure  - Vanilla structure mixins (required)
- **EndCityStructureAccessor** [mixin] interface, 17L - Invoker accessor exposing private EndCityStructure.generatePieces to EndCityStructureMixin.
   - api: target: EndCityStructure; @Invoker generatePieces
   - usedBy: EndCityStructureMixin
- **EndCityStructureMixin** [mixin] class, 155L - Overrides EndCityStructure.findGenerationPoint (HEAD, cancellable): in AeroWorld places exactly one End City (no ship) at the exact centre of each Layer 3 PLANET, reusing vanilla piece generation through the accessor.
   - api: target: EndCityStructure#findGenerationPoint; config: aeroworld_structures.mixins.json
   - uses: AeroWorldChunkGenerator, BodyType, ChunkKey, EndCityStructureAccessor, HighIslandGenerator, IslandData, IslandPlacer
- **LocateBiomeSourceMixin** [mixin] class, 22L - Redirects the getBiomeSource() call inside ServerLevel.findClosestBiome3d to AeroWorldChunkGenerator.fieldBiomeSource(), so /locate biome searches the same map as real chunks and LOD; the configured copy that structures use is not touched.
   - api: target: ServerLevel#findClosestBiome3d (@Redirect); config: aeroworld_structures.mixins.json
   - uses: AeroWorldChunkGenerator
- **NetherFortressStructureMixin** [mixin] class, 43L - Redirect in NetherFortressStructure.generatePieces: pins the fortress to Y -55..-50 (inside the Layer 1 giant cave).
   - api: target: NetherFortressStructure#generatePieces; config: aeroworld_structures.mixins.json
   - uses: AeroWorldChunkGenerator
- **OceanMonumentBuildingMixin** [mixin] class, 29L - Adapts the main building of the ocean monument (nested class of OceanMonumentPieces, named in the @Mixin targets string): the constructor constant 39 (vanilla bottom Y) is replaced by DeepLakeMonumentPlacement.MONUMENT_MIN_Y when it is set, and in postProcess the water fill top becomes the Layer 1 sea level when the piece's bounding box starts below Y 0 (deep-lake monument), otherwise vanilla.
   - api: @ModifyConstant on <init> (constant 39), @Redirect of Math.max in postProcess; config: aeroworld_structures.mixins.json
   - uses: DeepLakeMonumentPlacement, Layer1TerrainGenerator
- **OceanMonumentStructureMixin** [mixin] class, 54L - Overrides OceanMonumentStructure.findGenerationPoint: monuments exist only at the deep-lake centre chunk, one per lake, base at the flat lake floor.
   - api: target: OceanMonumentStructure#findGenerationPoint; config: aeroworld_structures.mixins.json
   - uses: AeroWorldChunkGenerator, DeepLakeMonumentPlacement, Layer1TerrainGenerator

### mixin/client  - Client mixins (config not required)
- **GameRendererMixin** [mixin] class, 24L - Cancels the game renderer's level render method (HEAD, parameters not captured) while GenOptState.renderOff is set, so no chunk meshing, entity, particle or Distant Horizons drawing happens; before cancelling it clears the frame buffer to black (the clear lives inside the cancelled call; without it the GUI smears over the previous frame) and calls GenOptMode.runDhRenderTasks() (DH LOD buffer uploads run as render-thread tasks that its render hook, now skipped, would run); GUI, chat and menus still draw.
   - api: target: GameRenderer#renderLevel; config: aeroworld_client.mixins.json (client side only)
   - uses: GenOptState

### mixin/dh  - Distant Horizons mixins (soft dependency)
- **AdjReadStatsMixin** [mixin-dh] class, 45L - Measurement only: times adjacent-section reads and no-row results. Gated by dhPoolStats.
   - api: target: FullDataSourceProviderV2#getAdjForDirection (@Redirect + RETURN); uses AeroAdjReadStats
   - uses: AeroAdjReadStats
- **BatchGenerationEnvironmentNeoforgeMixin** [mixin-dh] class, 40L - Three @Redirects in generateChunks of DH's neoforge chunk generator: replace the MAX_WORLD_GEN_CHUNK_BORDER_NEEDED constant with WORLD_GEN_BORDER and add WORLD_GEN_BORDER to extraRadius of both getIterator calls (-Daeroworld.dhBorder, default 0 = no extra border).
   - api: target: DhChunkGenerator#generateChunks; uses AeroThroughputLimits
   - uses: AeroThroughputLimits
- **CanQueueStatsMixin** [mixin-dh] class, 62L - Measurement only: why canQueueRetrievalNow admits or refuses tasks, queue depth, unsaved counts. Gated by -Daeroworld.dhStatsMixins.
   - api: target: GeneratedFullDataSourceProvider#canQueueRetrievalNow, setEstimatedRemainingRetrievalChunkCount (HEAD/RETURN); uses AeroHybridStats
   - uses: AeroHybridStats
- **CompleteSectionCacheMixin** [mixin-dh] class, 40L - Short-circuits getPositionsToRetrieve for sections already confirmed complete; records completion on RETURN.
   - api: target: GeneratedFullDataSourceProvider#getPositionsToRetrieve(JB) (HEAD cancellable + RETURN); uses AeroCompleteSectionCache
   - uses: AeroCompleteSectionCache
- **DhWorldGenBorderMixinPlugin** [mixin-dh] class implements IMixinConfigPlugin, 69L - IMixinConfigPlugin of aeroworld.mixins.json: applies DH mixins only if DH core Initializer is on the classpath and -Daeroworld.dhOff is not set; gates CanQueueStatsMixin by dhStatsMixins, PropagateStatsMixin, AdjReadStatsMixin and ReloadStatsMixin by dhPoolStats, LeanRingMixin by dhLeanRing or dhPoolStats, and ReloadCoalesceMixin by dhReloadQuietMs (not applied when 0 or less). getMixins() returns null (adds nothing).
   - api: shouldApplyMixin; onLoad
- **GeneratorBusyMixin** [mixin-dh] class, 27L - When DH reports the generation queue busy and a world-gen executor exists, reports busy only if in-progress tasks exceed DH thread count x IN_FLIGHT_SCALE (4); records the check in AeroThroughputLimits (BacklogGate). Uses inFlightScale (doubled during genopt).
   - api: target: WorldGenerationQueue#isGeneratorBusy (RETURN, cancellable)
   - uses: AeroThroughputLimits
- **LeanRingMixin** [mixin-dh] class, 94L - One mixin for the DH batch generator (all injects require = 0): probes around generateChunks (batch), CreateProtoChunkWrapper (ring), generateDirect (direct), bakeChunkBlockLighting (light) and createDhHeightMaps (hmap), plus LodDataBuilder#createFromChunk (lodbuild) and ChunkFileReader#CreateProtoChunk replaces the height argument of the chunk constructor through AeroLeanRing. Targets are the neoforge variants that run in the game (DhChunkGenerator, ChunkFileReader; the plain ChunkFileReader as fallback). Applied only with dhLeanRing or dhPoolStats.
   - api: target: DhChunkGenerator#generateChunks and #generateDirect (HEAD, RETURN, INVOKE before/after), ChunkFileReader#CreateProtoChunk (@ModifyArg index 2); uses AeroLeanRing
   - uses: AeroGenStageStats, AeroLeanRing
- **LodQuadTreeRealRadiusMixin** [mixin-dh] class, 20L - calcDetailLevelFromDistance returns the max detail level for any distance within the real-chunk radius (config realChunkRadius << 4 blocks), so leaves near the player stay at full detail. NOT REGISTERED in any mixins.json: inactive.
   - api: target: LodQuadTree#calcDetailLevelFromDistance (HEAD, cancellable); uses AeroThroughputLimits
   - uses: AeroThroughputLimits
- **LodRenderSectionAdjDiagMixin** [mixin-dh] class, 72L - Diagnostic, always active (not flag-gated): counts missing/empty neighbour sections returned by getRenderSourceForPos per detail level, logs the first 6 per level and a summary every 10000 lookups together with AeroAdjacencyCache.logSummary.
   - api: target: LodRenderSection#getRenderSourceForPos (RETURN)
   - uses: AeroAdjacencyCache
- **PropagateStatsMixin** [mixin-dh] class, 39L - Measurement only: wraps propagator parent/child update tasks to count tasks and repeats. Gated by dhPoolStats.
   - api: target: FullDataUpdatePropagatorV2#runParentUpdates, runChildUpdates (@Redirect); uses AeroPropStats
   - uses: AeroPropStats
- **QueueOrderStatsMixin** [mixin-dh] class, 37L - Measurement only: queue ordering stats when a detail-6 task starts. NOT REGISTERED: inactive.
   - api: target: WorldGenerationQueue#startWorldGenTaskGroup (HEAD); uses AeroHybridStats
   - uses: AeroHybridStats
- **RegenGateStatsMixin** [mixin-dh] class, 42L - Measurement only: why DH regeneration requests stop (gate conditions). NOT REGISTERED: inactive.
   - api: target: FullDataUpdatePropagatorV2#tryQueueRegeneration, queueRegeneration (HEAD); uses AeroHybridStats
   - uses: AeroHybridStats
- **ReloadCoalesceMixin** [mixin-dh] class, 69L - Delays DH quad-tree reloads (LodQuadTree). @Inject at HEAD of queuePosToReload (cancellable) takes the section and its four cardinal neighbours: positions below dhReloadExemptBelowDetail go straight to sectionsToReload, the others to this tree's AeroReloadCoalescer, and the original call is cancelled. @Inject at HEAD of reloadQueuedSections moves the positions that became ready into sectionsToReload. Applied unless -Daeroworld.dhReloadQuietMs is 0 or less (decided by DhWorldGenBorderMixinPlugin).
   - api: target: LodQuadTree#queuePosToReload, reloadQueuedSections; shadows sectionsToReload; require = 0; config: aeroworld.mixins.json
   - uses: AeroReloadCoalescer
- **ReloadStatsMixin** [mixin-dh] class, 41L - Measurement only (dhPoolStats): @Inject at HEAD of LodQuadTree#queuePosToReload records the trigger for the section and its four neighbours, and a @Redirect of uploadRenderDataToGpuAsync inside reloadQueuedSections records each rebuild and whether it started.
   - api: target: LodQuadTree#queuePosToReload (@Inject), reloadQueuedSections (@Redirect); uses AeroReloadStats; require = 0; config: aeroworld.mixins.json
   - uses: AeroReloadStats
- **RenderLoaderPriorityMixin** [mixin-dh] class, 16L - Replaces the Render Loader pool priority constant 6 in setupThreadPools with RENDER_LOADER_PRIORITY (default 6, so unchanged) and logs the values once; require = 0.
   - api: target: ThreadPoolUtil#setupThreadPools (@ModifyConstant 6)
   - uses: AeroThroughputLimits
- **RetrievalQueueLimitMixin** [mixin-dh] class, 14L - Multiplies the retrieval queue limit constant 20 (requests per thread) by QUEUE_SCALE (4) so workers do not idle. Uses queueScale (doubled during genopt).
   - api: target: GeneratedFullDataSourceProvider#getMaxRetrievalQueueCount (@ModifyConstant)
   - uses: AeroThroughputLimits
- **SaveDelayMixin** [mixin-dh] class, 19L - Sets LOD save delay (default 1 s via SAVE_DELAY_MS) instead of stock 10 s.
   - api: target: GeneratedFullDataSourceProvider#<init> (@ModifyConstant)
   - uses: AeroThroughputLimits
- **SqliteTuningMixin** [mixin-dh] class, 110L - Applies SQLite pragmas to DH repos after construction (cache_size 256 MB, mmap_size 256 MB, temp_store MEMORY, synchronous = AeroThroughputLimits.SQLITE_SYNC, currently NORMAL); runs wal_checkpoint(TRUNCATE) on close; invalidates adjacency/complete-section cache entries on save and deleteWithKey and clears both on deleteAll (FullDataSourceV2Repo only).
   - api: target: AbstractDhRepo#<init>, close, save, deleteWithKey, deleteAll; uses AeroAdjacencyCache, AeroCompleteSectionCache
   - uses: AeroAdjacencyCache, AeroCompleteSectionCache, AeroThroughputLimits
- **StandInTerrainMixin** [mixin-dh] class, 114L - Fills LOD holes: when getRenderSourceForPos returns null/empty and the target is below root detail, walks up the parent chain (loaded through AeroAdjacencyCache) to the first non-empty section, rebuilds the child chain downwards with updateFromDataSource, converts it to a render source and returns it as the stand-in.
   - api: target: LodRenderSection#getRenderSourceForPos (RETURN, cancellable); uses AeroAdjacencyCache
   - uses: AeroAdjacencyCache
- **TranslucentAdjWallMixin** [mixin-dh] class, 51L - Cancels makeAdjVerticalQuad for translucent (alpha < 255) side walls when the neighbour column is empty, its first point has zero height, or it has a translucent point overlapping the wall's Y range.
   - api: target: ColumnBox#makeAdjVerticalQuad (HEAD, cancellable)
- **WorldGenSpeedGateMixin** [mixin-dh] class, 23L - Gates worldgen thread start in favour of render loading when render queue is overloaded (render yield queue). Uses renderYieldLimit (8x the queue threshold during genopt). Experiment: with -Daeroworld.dhPausePropagation=true it also makes DH's updatePropagatorThreadsCanRun return false while genopt is active, so parent propagation waits while the DH world-gen queue holds 64+ tasks and runs otherwise; queued propagator work counts as activity for the genopt auto-off. Holding propagation through the whole run starves generation (measured: slower than baseline).
   - api: target: ThreadPoolUtil#worldGenThreadsCanRun (HEAD, cancellable)
   - uses: AeroThroughputLimits
- **WorldGenUtilRegenRadiusMixin** [mixin-dh] class, 17L - Overrides getMaxRegenDistanceInBlocks: 2 x real-chunk radius (blocks) + 128 when the radius is above 0, otherwise 0 (regeneration off).
   - api: target: WorldGenUtil#getMaxRegenDistanceInBlocks (HEAD, cancellable)
   - uses: AeroThroughputLimits


## Mixin configs

| Config (resources/) | Package | required | Plugin | Entries |
|---|---|---|---|---|
| aeroworld.mixins.json | mixin.dh | false | DhWorldGenBorderMixinPlugin | BatchGenerationEnvironmentNeoforgeMixin, LeanRingMixin, LodRenderSectionAdjDiagMixin, TranslucentAdjWallMixin, RetrievalQueueLimitMixin, CanQueueStatsMixin, RenderLoaderPriorityMixin, GeneratorBusyMixin, WorldGenSpeedGateMixin, SaveDelayMixin, SqliteTuningMixin, StandInTerrainMixin, CompleteSectionCacheMixin, WorldGenUtilRegenRadiusMixin, PropagateStatsMixin, AdjReadStatsMixin, ReloadStatsMixin, ReloadCoalesceMixin |
| aeroworld_structures.mixins.json | mixin.structure | true | none | NetherFortressStructureMixin, EndCityStructureMixin, EndCityStructureAccessor, OceanMonumentStructureMixin, OceanMonumentBuildingMixin, LocateBiomeSourceMixin |
| aeroworld_client.mixins.json | mixin.client | false | none | GameRendererMixin (client side only) |

Both are listed in `templates/META-INF/neoforge.mods.toml`. Classes in `mixin/dh` missing from the table (LodQuadTreeRealRadiusMixin, QueueOrderStatsMixin, RegenGateStatsMixin) are not registered and never apply (the plugin's `getMixins()` returns null). All DH targets live under `com.seibel.distanthorizons.*`.

## JVM flags (`-Daeroworld.*`)

| Flag | Default | Read by | Effect |
|---|---|---|---|
| dhOff | false | DhWorldGenBorderMixinPlugin, AeroSeedWorldGenBinding | no DH mixins, no DH generator override |
| dhPoolStats | false | DhWorldGenBorderMixinPlugin, AeroPoolStats, AeroPropStats, AeroAdjReadStats, AeroReloadStats, AeroGenStageStats | enables PropagateStatsMixin, AdjReadStatsMixin, ReloadStatsMixin, LeanRingMixin (ring timing only) and pool/propagator/adjacent-read/reload/real-chunk-stage measurement |
| verifyBiomes | false | AeroWorldChunkGenerator | compares every copied biome section with the biome source after the biomes stage and logs a MISMATCH error (slow, check only) |
| dhLeanRing | false | DhWorldGenBorderMixinPlugin, AeroLeanRing | enables LeanRingMixin and one-section placeholder chunks in the DH batch ring (needs dhBorder 0) |
| dhStatsMixins | false | DhWorldGenBorderMixinPlugin | enables CanQueueStatsMixin |
| dhstats | true | AeroHybridStats | hybrid loading counters and 30 s log (fed only by CanQueueStatsMixin today) |
| dhTwoPhase | false | AeroThroughputLimits | analytic SURFACE first, real chunk generation on repeat request (uses AeroLeafLedger) |
| dhRealLeafCap | 0 | AeroThroughputLimits | max concurrent real leaf generations (0 = unlimited) |
| dhRenderLoaderPriority | 6 (1..10) | AeroThroughputLimits | Render Loader pool thread priority |
| dhBorder | 0 (0..8) | AeroThroughputLimits | extra neighbour border for DH chunk generation |
| dhSaveDelayMs | 1000 (250..30000) | AeroThroughputLimits | LOD save delay |
| dhReloadQuietMs | 2500 | DhWorldGenBorderMixinPlugin, AeroReloadCoalescer | quiet time before a held section reload is released; 0 or less disables the coalescing (ReloadCoalesceMixin not applied) |
| dhReloadHoldMs | 8000 (min = quiet) | AeroReloadCoalescer | ceiling on how long a held reload can be postponed |
| dhReloadExemptBelowDetail | 7 | AeroReloadCoalescer | sections with a lower detail level are reloaded without delay |
| dhCascadeLeafRadius | 0 | AeroCascadeLeaf | experiment radius; 0 = off (class unwired) |
| dhStructures | true | AeroStructureMarkers | `false` disables structure icons on LOD |
| biomeOverlay | water,plateau,rivers | AeroBiomeSource (OVERLAY), AeroWorldChunkGenerator | terrain layers of the field biome map: comma list of water (oceans, beaches, deep_lake), plateau (ashen_plateau, same as listing it in biomeLand), peaks and ridges (mountain biomes, these change the land layout), rivers (river and frozen_river in land channels). `none` or an empty value turns all off; an unknown value is ignored with a warning |
| biomeLand | empty | AeroBiomeSource (LAND) | comma list of land biomes taken from the real map: frozen_peaks, jagged_peaks, stony_peaks, windswept_hills, alpine_meadow, karst_highlands, volcanic_wastes, ashen_plateau; an unknown name is ignored with a warning |
| biomeSync | false | AeroWorldChunkGenerator | experimental. `false`: seeding replaces only a copy of the biome source and real chunks and LOD read the field instance (with the layers of biomeOverlay and biomeLand). `true`: seed and Layer 1 ring checker are applied to that instance in place, which changes real-chunk biomes and ignores biomeOverlay and biomeLand; do not enable on existing worlds |

## Resource and data files

| Path | Role |
|---|---|
| templates/META-INF/neoforge.mods.toml | Mod metadata with Gradle placeholders. Required: neoforge, minecraft, physical_structures [1,). Optional: distanthorizons. Registers both mixin configs. |
| aeroworld.mixins.json, aeroworld_structures.mixins.json, aeroworld_client.mixins.json | Mixin configs (see above). |
| assets/aeroworld/lang/en_us.json, ru_ru.json | Translations. |
| data/aeroworld/dimension_type/aeroworld.json | Dimension type: min_y -64, height and logical_height 2096, skylight on, no ceiling. |
| data/aeroworld/dimension/aeroworld.json | Level stem: generator `aeroworld:aero_generator`, biome source `aeroworld:aero_biome_source` (preset minecraft:overworld), vanilla noise settings overworld, and the `aero_settings` for layer2, layer3, layer4 (decoded by AeroWorldSettings). |
| data/aeroworld/worldgen/world_preset/aeroworld.json | World preset: overworld uses the aeroworld dimension, Nether and End stay vanilla. |
| data/minecraft/tags/worldgen/world_preset/normal.json | Adds `aeroworld:aeroworld` to the selectable presets. |
| data/aeroworld/presets/*.json (default, dense_archipelago, grand_isolation, skyblock_classic, vast_wilderness) | Alternative `aero_settings` value sets with a `_description`; copy into the dimension JSON. Not read by Java. |
| data/aeroworld/worldgen/biome/*.json | Custom biome clones (`aeroworld:<name>`) for Layer 1 and islands, including plateau, deep_lake, wisteria_grove, volcanic_wastes, karst_highlands, ashen_plateau, wheat_fields (plains without vegetation features; wheat comes from buildSurface and AeroColumnModel). Chosen by AeroBiomeSource. |
| data/aeroworld/tags/worldgen/biome/aero_biomes.json | Tag `#aeroworld:aero_biomes` listing all custom biomes. |
| data/aeroworld/neoforge/biome_modifier/remove_ores.json | remove_features of ore features on `#aeroworld:aero_biomes`. |
| data/aeroworld/worldgen/configured_feature, placed_feature | Custom features: wisteria, flower_wisteria, cherry_or_wisteria, lavafall. |
| data/aeroworld/worldgen/structure_set/deep_lake_monuments.json | minecraft:monument with placement `aeroworld:deep_lake_monument` (DeepLakeMonumentPlacement). |
| data/aeroworld/loot_table/gameplay/layer2, layer3, layer4/ | vault_normal, vault_ominous, trial_spawner_normal, trial_spawner_ominous for each layer; ids held in VaultTrialLootConfig. |
| data/minecraft/worldgen/structure/end_city.json, bastion_remnant.json | Vanilla structure overrides: biomes `#aeroworld:aero_biomes`; bastion start height moved into the Layer 1 cave (fortress is handled by NetherFortressStructureMixin). |
| data/minecraft/worldgen/structure_set/*.json | Vanilla structure placement overrides for the dimension. |
| data/minecraft/tags/worldgen/biome/has_structure/*.json, is_overworld.json, required_ocean_monument_surrounding.json | Biome tags mapping vanilla structures to `aeroworld:*` biomes. |
| data/physical_structures/physical_structures/tank21.json, data/physical_structures/structures/tank21.nbt | Physical structure definition (id physical_structures:tank21, rotation none) and its NBT. Registered in code by AeroWorld.registerAeroStructures. |
