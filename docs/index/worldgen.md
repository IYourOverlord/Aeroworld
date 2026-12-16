# Index: Worldgen, Biomes, Layers, Noise & Vaults

Packages: `worldgen`, `worldgen.biome`, `worldgen.cache`, `worldgen.carver`, `worldgen.feature`, `worldgen.feature.vault`, `worldgen.layer`, `worldgen.noise`, `worldgen.util` (43 files).
Paths relative to `src/main/java/org/example/aeroworld/`.

## `worldgen`
- **AeroWorldChunkGenerator** `[gen-core, 504L]` — Dimension `ChunkGenerator` (`NoiseBasedChunkGenerator` subclass; `minY -64`, `genDepth 2164`, `seaLevel 0`). Owns layer generators & caches; lazily seeded via `createState`/`initializeWithSeed` (recreates `AeroWorld.structureScheduler`). Holds `fieldBiomeSource` (chunks/LOD) and configured copy (structure checks). Stages timed via `AeroGenStageStats`: `createBiomes`, `createStructures` (runs `StructureSupportValidator`), `fillFromNoise` (Layer 1–4 + `Layer2StructurePlacer`), `buildSurface` (Layer 1), `applyBiomeDecoration` (vanilla, cleanup, `Layer1OreFilter`, Layer 2 trees, vaults, Ancient City support).
  - `api`: `getLowerIslands/getHighIslands/getUpperIslands/getLayer1Terrain/getSettings/getAeroBiomeSource/fieldBiomeSource`, `getBaseColumn`, `initializeWithSeed(long)`, `CODEC`

## `worldgen.biome`
- **AeroBiomeRegistryCache** `[biome, 67L]` — Caches dynamic biome registry (`aeroworld:*`) on server start for off-thread lookup; cleared on server stop.
  - `api`: `get(ResourceLocation) -> Optional<Holder<Biome>>`
- **AeroBiomeSource** `[biome, 546L]` — Dual-role `BiomeSource` (field vs configured copy). `resolveFieldBiomeAt` is single formula for chunks, LOD, and `Layer1TerrainGenerator.isJungle`; `resolveLayer1Biome` is the pure ladder (`deep_lake`, `ocean`, `beach`, `plateau`, `ridge`, `peaks`, climate) + `deep_dark` & island biomes. Includes `BiomeColumnCache`/`ColumnBiomes` for 4x4 quart LOD sharing.
  - `api`: `getNoiseBiome`, `getLayer1BiomeName`, `columnBiomes(x, z)`, `static resolveLayer1Biome`, `resolveFieldBiome`, `resolveFieldBiomeAt`, `resolveIslandBiome`, `temperature`, `humidity`, `withSeed`, `withRingChecker`, `reconfigure`, `attachTerrain`, `OVERLAY`, `LAND`, `DEFAULT_SEED`, `CODEC`
- **BiomeOverlay** `[biome, 105L]` — Pure (no MC) field-map overlay logic: `WATER`, `PLATEAU`, `PEAKS`, `RIDGES`, `RIVERS`. Parses `-Daeroworld.biomeOverlay` / `biomeLand`, selects real vs frozen terrain inputs lazily, adds rivers, compares sources for `biomeAt`.
  - `api`: `fromProperty`, `parse`, `parseLand`, `select`, `resolveWithLand`, `withRiver`, `compareSources`, `LAND_BIOMES`, `DEFAULT`, `Inputs`, `Real`
- **BiomeOverlaySelfCheck** `[selfcheck, 139L]` — Standalone `main` check for `BiomeOverlay`.

## `worldgen.cache` & `worldgen.util`
- **BodyType** `[data, 6L]` — Enum `METEORITE | PLANET` for Layer 3 bodies (50/50 from centre).
- **ChunkIslandCache** `[cache, 75L]` — Bounded FIFO cache (4096 entries, `StampedLock`) of island-centre lists keyed by `(layerId, chunk)` (`0`=Lower, `1`=High, `2`=Upper).
  - `api`: `get(layerId, cx, cz, factory)`, `invalidate`, `size`, `release/releaseAll` (no-ops)
- **ChunkKey** `[util, 17L]` — Packs `(x, z)` ints into one `long` (`x` high 32 bits). `api`: `of(x, z)`, `x(key)`, `z(key)`
- **IslandCache** `[cache, 70L]` — Thread-safe bounded FIFO cache (512 entries) of `IslandData` per island centre. `api`: `get(cx, cz, factory)`, `invalidate`
- **IslandData** `[data, 101L]` — Immutable island properties: centre, `bottomY`/`topY`, radius, shape profile/noise, Layer 3 ellipsoid axes/`BodyType`, Layer 4 tentacles. `api`: ctors per layer, `height()`, `centerY()`, `getEffectiveRadius()`
- **Layer1ColumnCache** `[cache, 86L]` — Per-chunk 256-column cache (`surfaceY`, plateau flag, `caveTop`, `caveBottom`, lush cave top/floor, `AeroCenote.Column`). `Layer1TerrainGenerator` keeps 16-slot `ThreadLocal` ring (`cx&3, cz&3`). `api`: `isForChunk`, `initForChunk(cx, cz, Layer1TerrainGenerator)`
- **ChunkWriter** `[util, 8L]` — World-coord block read/write interface: `setBlockState(wx, wy, wz, state)`, `getBlockState`.
- **ChunkAccessWriter** `[util, 26L]` — `ChunkWriter` over `ChunkAccess` via `setBlockState` (updates heightmaps).
- **SectionDirectChunkWriter** `[util, 43L]` — `ChunkWriter` writing directly into `LevelChunkSection` (bypasses heightmap/block-count side effects; parallel-safe).

## `worldgen.noise`
- **AeroNoise** `[noise, 111L]` — Seeded Perlin gradient noise (quintic fade). `api`: `noise2D`, `noise3D`, `fbm2D`, `fbm3D`
- **IslandPlacer** `[noise, 337L]` — Deterministic island grid: 1 candidate/cell gated by `spawnChance`, push-apart, archipelago centres (25% when enabled) + 5–6 satellites 40–70 blocks away. Returns packed `ChunkKey` centres.
  - `api`: `getIslandCentresForChunk(cx, cz, radius[, maxInfluence])`, `getCentreForCell`, `isArchipelagoCentre`, `getSatellitesForCentre`, `findArchipelagoCentreFor`, `NO_ISLAND`
- **IslandShape** `[noise, 118L]` — Radial-profile helpers for Layer 2 islands (linear/convex/concave/stepped + edge noise, `XZCache`). Not an SDF.
  - `api`: `precomputeXZ`, `isSolid`, `isSurface`, `isSubsurface`, `getSurfaceY`, `computeProfile`

## `worldgen.layer`
- **Layer1TerrainGenerator** `[gen-layer1, 1117L]` — Layer 1 (`-64..300`, `SEA_LEVEL 0`): custom noise terrain (continentality, erosion, ridges), `PlainsLand` mask + `wheat_fields` farmland/wheat, `AeroRiverNetwork` valleys/channels, `PlateauTerrace` ashen canyons, giant cave (`Y -50..-25`), mountain lush caves (`Y >= 36`, 2-block crust, moss ceiling, vines, terraced floor/pools at `Y 12..20`), jungle `AeroCenote` sinkholes (512-block cells, clay sphere cut at `9/10 R`, real-chunk dripstone/pickles), bedrock, deep-lake dig (`-50`), strata/badlands surface.
  - `api`: `getHeight/getTopmostHeight(wx, wz)`, `getHeight(wx, wz, plateauOut)`, `fillTerrain(ChunkWriter, cx, cz)`, `buildSurface(chunk, biomeFn)`, `isDeepLake`, `getDeepLakeCentre`, `getContinentality/getErosion/getRidgeStrength`, `isRiverChannel`, `cenoteAt/cenoteColumn/cenoteBuffer`, `computeCaveTop/Bottom`, `lushAirTopFromMin`, `lushIsWet`, `lushAirTop`, `lushFloorY`, `lushVineLength`, `getPlateauMask`
- **Layer1FlatGenerator** `[gen-layer1, 42L]` — Compat wrapper around `Layer1TerrainGenerator` for structure validation/biome source. `api`: `getTerrainGenerator()`, `surfaceHeight`, `topmostHeight`
- **AeroCenote** `[gen-layer1, 48L]` — Pure math for jungle cenote sphere + `1.5`-block clay shell + rim water source. `api`: `column(wx, wz) -> Column`, `cutHeight`, `openingRadius2`, `OPEN`, `ABSENT`
- **AeroRiverNetwork** `[gen-layer1, 227L]` — Pure seed-based river/lake/deep-lake graph (`DEEP_LAKE_SHARE = 10%` of sink lakes, `VALLEY_OUTER_MAX = 96`). Carves only; water from Layer 1 sea fill. `api`: `sample(wx, wz, cont) -> Sample(river, lake, deep, valley)`, `deepLakeCentre(cx, cz)`
- **PlainsLand** `[gen-layer1, 31L]` — Pure math for plains landmass (~20% at `>= BIOME_MASK 0.60`) and `wheat_fields` split. `api`: `mask`, `wheat`, `lift`, `CONT`, `EROSION`, `BIOME_MASK`, `HILL_LIFT`, `HILL_AMP`
- **PlateauTerrace** `[gen-layer1, 132L]` — Pure math for `ashen_plateau` canyons/gullies/pillars/bridges (`FLOOR_Y = 8`). `api`: `mask`, `core`, `gully`, `pillar`, `bridge`, `column`, `terrace`, `hasBridgeVoid`
- **LowerIslandGenerator** `[gen-layer, 768L]` — Layer 2 (`400..500`, `LAYER_ID 0`): cone islands (4 profiles), archipelagos, rim trees, stalactites, bridges (`fillBridges` real, `collectBridgeBlocks` + `sampleTreeColumn` LOD).
  - `api`: `getIslandData`, `fillChunk`, `placeTreesInRegion`, `clearVanillaVegetationInCentralZone`, `getPlacer()`, `getShape()`, `releaseChunkCache`, `collectBridgeBlocks`, `sampleTreeColumn`, `getDeformedBottomY`, `getCachedIslandCentresForChunk`
- **LowerIslandGeneratorAccess** `[data, 5L]` — Narrow interface exposing `worldSeed()` for deterministic tier predicates.
- **Layer2StructurePlacer** `[gen-layer, 67L]` — Enqueues `physical_structures:tank21` at standalone `RICH` Layer 2 island centres via `AeroWorld.structureScheduler`. `api`: `placeForChunk`
- **HighIslandGenerator** `[gen-layer, 608L]` — Layer 3 (`1000..1100`, `LAYER_ID 1`): hollow meteorites & solid planets with 3 asteroid rings. `api`: `getIslandData`, `getIslandYBounds`, `getIslandRadius`, `fillChunk`, `getRingYRange`
- **UpperIslandGenerator** `[gen-layer, 420L]` — Layer 4 (`1900..2031`, `LAYER_ID 2`): jellyfish islands (dome + 10 tentacles 90–120 long). `api`: `getIslandData`, `fillChunk`, `getCachedIslandCentresForChunk`, `getSearchRadius`, `getPlacer()`, `releaseChunkCache`
- **SelfChecks** `[selfcheck]` (not runtime): `AeroBiomeParitySelfCheck` (144L), `AeroCenoteSelfCheck` (45L), `AeroRiverNetworkSelfCheck` (143L), `AeroShoreSelfCheck` (28L), `PlainsLandSelfCheck` (30L), `PlateauTerraceSelfCheck` (127L).

## `worldgen.carver`, `feature` & `feature.vault`
- **SinkholeCarver** `[gen-layer1, 179L]` — Karst sinkhole carver. **UNWIRED** (`applyCarvers` disables vanilla carvers). `api`: `carveChunk(ChunkAccess, long, HeightSampler)`
- **Layer1OreFilter** `[gen-layer1, 64L]` — Strips leaked vanilla ores in `applyBiomeDecoration`. `api`: `applyToChunk(ChunkAccess)`
- **IslandVaultTrialCache** `[vault, 65L]` — Per-layer progress cache tracking vault/trial counts across chunks. `api`: `getOrCreate`, `release`, `Progress`
- **IslandVaultTrialGenerator** `[vault, 453L]` — Places Vault & Trial Spawner blocks inside islands. `api`: `placeForIsland`, `placeForEllipsoidIsland`, `placeForJellyfishIsland`
- **Layer2VaultTrialPlacer** `[vault, 146L]` — Layer 2 vault/trial entry (archipelago centre `MEDIUM`, 25% satellites `POOR`, standalone 50/35/15% `POOR/MEDIUM/RICH`). `api`: `placeForChunk`, `archipelagoCentreTier()`, `satelliteTier()`, `pickTierStatic`
- **Layer3VaultTrialPlacer** `[vault, 99L]` — Layer 3 vault/trial entry. `api`: `placeForChunk`
- **Layer4VaultTrialPlacer** `[vault, 99L]` — Layer 4 vault/trial entry. `api`: `placeForChunk`
- **VaultTrialLootConfig** `[vault, 56L]` — Record of vault/trial loot table IDs + spawn potentials (`LAYER_2`, `LAYER_3`, `LAYER_4`).
- **VaultTrialSpawnTier** `[vault, 26L]` — Enum `POOR(1,1)`, `MEDIUM(2,3)`, `RICH(3,5)`. `api`: `vaultCount()`, `trialSpawnerCount()`
