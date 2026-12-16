# Index: Mixin Configs, JVM Flags & Resources

## Mixin Configs (`src/main/resources/`)
| Config | Package | Required | Plugin | Notes |
|---|---|---|---|---|
| `aeroworld.mixins.json` | `mixin.dh` | false | `DhWorldGenBorderMixinPlugin` | 19 entries (DH soft-dep); 3 unregistered (`LodQuadTreeRealRadiusMixin`, `QueueOrderStatsMixin`, `RegenGateStatsMixin`) |
| `aeroworld_structures.mixins.json` | `mixin.structure` | true | none | 6 entries (EndCity, LocateBiomeSource, NetherFortress, OceanMonument) |
| `aeroworld_client.mixins.json` | `mixin.client` | false | none | 1 entry (`GameRendererMixin`, client-only) |

## JVM Flags (`-Daeroworld.*`)
| Flag | Default | Read by | Effect |
|---|---|---|---|
| `dhOff` | `false` | `DhWorldGenBorderMixinPlugin`, `AeroSeedWorldGenBinding` | Disables DH mixins & generator override |
| `dhPoolStats` | `false` | Mixin plugin, `Aero*Stats` | Enables pool/prop/adjRead/reload/genstages measurement & mixins |
| `dhStatsMixins` | `false` | `DhWorldGenBorderMixinPlugin` | Enables `CanQueueStatsMixin` |
| `dhstats` | `true` | `AeroHybridStats` | Hybrid loading counters & 30s log |
| `dhLeanRing` | `false` | Mixin plugin, `AeroLeanRing` | 1-section ring chunks in DH batch (needs `dhBorder 0`) |
| `dhTwoPhase` | `false` | `AeroThroughputLimits` | Analytic SURFACE first, real chunk on repeat (`AeroLeafLedger`) |
| `dhRealLeafCap` | `0` | `AeroThroughputLimits` | Max concurrent real leaf gens (`0` = unlimited) |
| `dhRenderLoaderPriority` | `6` (1..10) | `AeroThroughputLimits` | Render Loader thread priority |
| `dhBorder` | `0` (0..8) | `AeroThroughputLimits` | Extra neighbour border for DH chunk gen |
| `dhSaveDelayMs` | `1000` (250..30000) | `AeroThroughputLimits` | LOD save delay |
| `dhReloadQuietMs` | `2500` | Mixin plugin, `AeroReloadCoalescer` | Quiet time before reload release (`<=0` disables `ReloadCoalesceMixin`) |
| `dhReloadHoldMs` | `8000` | `AeroReloadCoalescer` | Max hold time for delayed reload |
| `dhReloadExemptBelowDetail` | `7` | `AeroReloadCoalescer` | Details below this reload immediately |
| `dhCascadeLeafRadius` | `0` | `AeroCascadeLeaf` | Unwired experiment (`0` = off) |
| `dhStructures` | `true` | `AeroStructureMarkers` | `false` disables structure icons on LOD |
| `verifyBiomes` | `false` | `AeroWorldChunkGenerator` | Logs `MISMATCH` if copied biome section differs from source (slow) |
| `biomeOverlay` | `water,plateau,rivers` | `AeroBiomeSource`, `AeroWorldChunkGenerator` | Field biome map layers (`water`, `plateau`, `peaks`, `ridges`, `rivers`, `none`) |
| `biomeLand` | empty | `AeroBiomeSource` | Land biomes taken from real map (`frozen_peaks`, `jagged_peaks`, `stony_peaks`, `windswept_hills`, `alpine_meadow`, `karst_highlands`, `volcanic_wastes`, `ashen_plateau`) |
| `biomeSync` | `false` | `AeroWorldChunkGenerator` | Experimental: seeds field source in place (breaks existing worlds) |

## Resource & Data Files (`src/main/resources/`)
- `templates/META-INF/neoforge.mods.toml`: Requires `neoforge`, `minecraft`, `physical_structures [1,)`; optional `distanthorizons`.
- `assets/aeroworld/lang/en_us.json`, `ru_ru.json`: Translations.
- `data/aeroworld/dimension_type/aeroworld.json`: `min_y -64`, `height`/`logical_height 2096`, skylight on.
- `data/aeroworld/dimension/aeroworld.json`: `aeroworld:aero_generator`, `aeroworld:aero_biome_source`, `aero_settings` (`AeroWorldSettings`).
- `data/aeroworld/worldgen/world_preset/aeroworld.json` + `data/minecraft/tags/worldgen/world_preset/normal.json`: World preset (Overworld = AeroWorld; Nether/End vanilla).
- `data/aeroworld/presets/*.json`: Reference `aero_settings` presets (not read by Java).
- `data/aeroworld/worldgen/biome/*.json` + `tags/worldgen/biome/aero_biomes.json`: Custom `aeroworld:*` biomes (`plateau`, `deep_lake`, `wisteria_grove`, `volcanic_wastes`, `karst_highlands`, `ashen_plateau`, `wheat_fields`, etc.).
- `data/aeroworld/neoforge/biome_modifier/remove_ores.json`: Removes ore features on `#aeroworld:aero_biomes`.
- `data/aeroworld/worldgen/{configured_feature,placed_feature}`: `wisteria`, `flower_wisteria`, `cherry_or_wisteria`, `lavafall`.
- `data/aeroworld/worldgen/structure_set/deep_lake_monuments.json`: `minecraft:monument` with `aeroworld:deep_lake_monument`.
- `data/aeroworld/loot_table/gameplay/layer{2,3,4}/`: Vault & trial spawner loot tables (`VaultTrialLootConfig`).
- `data/minecraft/worldgen/structure/{end_city,bastion_remnant}.json`, `structure_set/*.json`, `tags/worldgen/biome/...`: Vanilla structure overrides & biome tags.
- `data/physical_structures/physical_structures/tank21.json`, `structures/tank21.nbt`: Physical structure registered by `AeroWorld.registerAeroStructures`.
