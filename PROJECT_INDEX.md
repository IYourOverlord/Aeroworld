# AeroWorld — Project Index

Compact architecture router & card catalog for `src/` (verified 2026-12-16, git `adad06d`, 150 `.java` files).
Minecraft 1.21.1 | NeoForge 21.1.x | Java 21 | Root package: `org.example.aeroworld`.

> **How to use**: Read this router first, then open **only** the relevant shard in `docs/index/`.
> **Update rule**: When adding/removing/refactoring a class, update its shard card (1-line purpose + `api`) and the file count. Keep descriptions factual; no history, no TODOs.

## Card Catalog Shards (`docs/index/`)

| Shard | Packages covered | Files | When to read |
|---|---|---|---|
| [core.md](file:///c:/MYmods/1.21.1/NeoForge/AeroWorld/docs/index/core.md) | `(root)`, `config`, `registry`, `client`, `command`, `event`, `spawning`, `structure`, `mixin.client` | 27 | Mod boot, configs, `/aeroworld` & `genopt`, tick handlers, physical structure queue |
| [worldgen.md](file:///c:/MYmods/1.21.1/NeoForge/AeroWorld/docs/index/worldgen.md) | `worldgen`, `biome`, `cache`, `carver`, `feature`, `feature.vault`, `layer`, `noise`, `util` | 43 | ChunkGenerator, Layer 1–4 terrain/islands, biomes, caches, vaults |
| [structures.md](file:///c:/MYmods/1.21.1/NeoForge/AeroWorld/docs/index/structures.md) | `worldgen.structure`, `mixin.structure` | 15 | Structure validation, End City / Monument / Fortress mixins, Ancient City support |
| [dh.md](file:///c:/MYmods/1.21.1/NeoForge/AeroWorld/docs/index/dh.md) | `worldgen.column`, `worldgen.dh`, `mixin.dh` | 65 | Distant Horizons LOD, `AeroColumnModel`, DH caches/limits/stats, DH mixins |
| [resources.md](file:///c:/MYmods/1.21.1/NeoForge/AeroWorld/docs/index/resources.md) | `resources/` | — | Mixin configs, `-Daeroworld.*` JVM flags, datapack JSONs, loot tables |

## Dimension & Layers

Dimension `aeroworld:aeroworld`: `min_y = -64`, `height = 2096`, `getGenDepth = 2164`, `SEA_LEVEL = 0`.

| Layer | Y range | Generator (`worldgen/layer/`) | `LAYER_ID` | Settings (`config/`) |
|---|---|---|---|---|
| 1 surface | `-64..300` | `Layer1TerrainGenerator` | — | fixed in code |
| 2 lower islands | `400..500` | `LowerIslandGenerator` | `0` | `Layer2Settings` |
| 3 high bodies | `1000..1100` | `HighIslandGenerator` | `1` | `Layer3Settings` (+`Layer3BodySettings`) |
| 4 jellyfish | `1900..2031` | `UpperIslandGenerator` | `2` | `Layer4Settings` |

## Runtime Flows

1. **Boot**: `AeroWorld` → `AeroWorldConfig.register`, `AeroRegistries.register` (`AeroDimensions`, `aero_biome_source`, `deep_lake_monument`), bus listeners (`ProximityTriggerHandler`, `SpawnerProximityHandler`, `ShorelineWaveHandler`, `AeroStructureListener`, `AeroWorldCommands`, `AeroPlayerAnchors`, `AeroBiomeRegistryCache`), `AeroSeedWorldGenBinding.registerIfDhPresent`; `FMLLoadCompleteEvent` registers `physical_structures:tank21`.
2. **ChunkGen** (`AeroWorldChunkGenerator`): `fillFromNoise` → `Layer1TerrainGenerator.fillTerrain` (incl. lush caves & cenotes) + Layer 2/3/4 `fillChunk` via `SectionDirectChunkWriter` + `Layer2StructurePlacer.enqueue`; `buildSurface` → `Layer1TerrainGenerator.buildSurface`; `applyBiomeDecoration` → vanilla, `StructureSupportValidator.postPlacementCleanup`, `Layer1OreFilter`, Layer 2 trees, `Layer2/3/4VaultTrialPlacer` → `IslandVaultTrialGenerator`, `AncientCityIslandSupportPlacer`. `applyCarvers` only seeds lazily.
3. **Structures**: `createStructures` → `StructureSupportValidator.validate` (`StructureCategoryResolver`, `TerrainColumnSampler`, `ValidationResult`); `mixin.structure` overrides End City (Layer 3 planets), Fortress (Layer 1 giant cave), Ocean Monument (deep lakes).
4. **Physical Structures** (`tank21` on `RICH` Layer 2 islands): worldgen `IslandStructureScheduler.enqueue` → server tick `flushToPersistence` → `PendingStructureData` → `ProximityTriggerHandler` (96 XZ / 128 Y) → `PhysicalStructures` → `AeroStructureListener` (or `/aeroworld forcePlacePending`).
5. **Distant Horizons LOD**: `AeroSeedWorldGenBinding` → `AeroSeedWorldGenerator.generateLod`. Detail-0 leaves near player (`AeroPlayerAnchors`, `realChunkRadius`) → DH real chunk gen (single-phase or `AeroLeafLedger` two-phase); other sections → analytic `AeroColumnModel.buildSpans` (`AeroStructureCover`, `AeroTreeCover`, `Layer1ColumnCache`, layer gens, `AeroBiomeSource`) → `AeroStructureMarkers` / `SliceVote` → `AeroColumnWriter`. Tuning/caches: `AeroThroughputLimits`, `AeroAdjacencyCache`, `AeroCompleteSectionCache`, `mixin.dh`.

## Biome Maps (`AeroWorldChunkGenerator` holds 2 `AeroBiomeSource`s)

| | **Field** | **Configured copy** |
|---|---|---|
| Created | `AeroWorldChunkGenerator` ctor | `applySeed`: `withSeed(seed).withRingChecker(layer1)` |
| Used by | `createBiomes`, `getAeroBiomeSource` (LOD, `biomeAt`), `/locate biome` (`LocateBiomeSourceMixin`) | `getBiomeSource()` (structure checks, monuments) |
| Temp / Humid | `DEFAULT_SEED` | world seed |
| Terrain inputs | frozen `FIELD_*` + real only for `OVERLAY` & `LAND` | all real, overlay null |

- Single formula: `AeroBiomeSource.resolveFieldBiomeAt` (used by `getNoiseBiome`, `getLayer1BiomeName`, `Layer1TerrainGenerator.isJungle`).
- `-Daeroworld.biomeSync=true` reconfigures field in place (ignores `OVERLAY`/`LAND`; do not enable on existing worlds). `/aeroworld biomeAt` compares both.
