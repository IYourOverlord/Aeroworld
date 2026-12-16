# Index: Structure Validation & Mixins

Packages: `worldgen.structure`, `mixin.structure` (15 files).
Paths relative to `src/main/java/org/example/aeroworld/`.

## `worldgen.structure`
- **AncientCityIslandSupportPlacer** `[structure-gen, 120L]` — Builds stepped stone platform under ancient cities so they do not float in Layer 1 cave void.
  - `api`: `placeSupportForChunk(WorldGenLevel, ChunkAccess)`
- **DeepLakeMonumentPlacement** `[structure-gen, 51L]` — Custom `StructurePlacement` (`aeroworld:deep_lake_monument`): one start per deep lake at centre chunk with flat floor at `DEEP_LAKE_FLOOR_Y`.
  - `api`: `isPlacementChunk`, `CODEC`
- **StructureCategory** `[structure-gen, 19L]` — Enum `SURFACE`, `ISLAND`, `UNDERGROUND`, `WATER`, `SKY_FLOATING`, `DENY`.
  - `api`: `requiresSolidGround()`, `requiresLayerBoundsCheck()`
- **StructureCategoryResolver** `[structure-gen, 130L]` — Maps structure `ResourceLocation` (+ Y / actual layer) to `StructureCategory` via deny/whitelist/token rules.
  - `api`: `resolve`, `resolveForY`, `resolveForActualLayer`, `isIslandLayerY`, `isVoidGapY`
- **StructureSupportValidator** `[structure-gen, 367L]` — Validates vanilla structure starts against custom terrain (samples support grid, median sole Y, logs rejections) and erases rejected structures post-placement.
  - `api`: `validate(id, start, heightSampler) -> ValidationResult`, `postPlacementCleanup(region, chunk, ...)`, `medianOf`
- **SupportSample** `[structure-gen, 3L]` — Record `(x, z)` of a failed support probe point.
- **TerrainColumnSampler** `[structure-gen, 420L]` — Answers solidity/water/island-top queries per XZ without reading blocks (uses Layer 1–4 math & caches). `SAMPLE_GRID_STEP = 8`.
  - `api`: `groundHeightAt`, `hasSolidBelow`, `isWaterCoveredAt`, `getIslandTopY`, `hasCollision`, `resolveActualLayer`
- **ValidationResult** `[structure-gen, 120L]` — Validation outcome (`accepted`/`denied`/`voidGap`/`insufficientSupport`/`skyFloating`/`water`) with bounds and failed `SupportSample`s.
  - `api`: static factories, `isAccepted()`
- **StructureSoleYSelfCheck** `[selfcheck, 12L]` — Standalone check for `StructureSupportValidator.medianOf` (requires MC on classpath, `-ea`).

## `mixin.structure` (`aeroworld_structures.mixins.json`, required)
- **EndCityStructureAccessor** `[mixin, 17L]` — `@Invoker` exposing `EndCityStructure.generatePieces`.
- **EndCityStructureMixin** `[mixin, 155L]` — `EndCityStructure#findGenerationPoint` (HEAD, cancellable): in AeroWorld places one End City (no ship) at exact centre of each Layer 3 `PLANET`.
- **LocateBiomeSourceMixin** `[mixin, 22L]` — `ServerLevel#findClosestBiome3d` (`@Redirect` `getBiomeSource()`): redirects `/locate biome` to `AeroWorldChunkGenerator.fieldBiomeSource()`.
- **NetherFortressStructureMixin** `[mixin, 43L]` — `NetherFortressStructure#generatePieces` (`@Redirect`): pins fortress to Y -55..-50 (Layer 1 giant cave).
- **OceanMonumentBuildingMixin** `[mixin, 29L]` — `OceanMonumentPieces.MonumentBuilding`: replaces constructor constant `39` with `DeepLakeMonumentPlacement.MONUMENT_MIN_Y` when set; redirects water fill top in `postProcess` to Layer 1 sea level if below Y 0.
- **OceanMonumentStructureMixin** `[mixin, 54L]` — `OceanMonumentStructure#findGenerationPoint`: monuments only at deep-lake centre chunk, one per lake, base at flat lake floor.
