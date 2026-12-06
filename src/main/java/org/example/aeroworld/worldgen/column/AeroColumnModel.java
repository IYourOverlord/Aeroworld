package org.example.aeroworld.worldgen.column;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.example.aeroworld.worldgen.biome.AeroBiomeSource;
import org.example.aeroworld.worldgen.cache.BodyType;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.cache.Layer1ColumnCache;
import org.example.aeroworld.worldgen.layer.AeroCenote;
import org.example.aeroworld.worldgen.layer.HighIslandGenerator;
import org.example.aeroworld.worldgen.layer.Layer1TerrainGenerator;
import org.example.aeroworld.worldgen.layer.LowerIslandGenerator;
import org.example.aeroworld.worldgen.layer.UpperIslandGenerator;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AeroColumnModel {

    private static final BlockState BS_STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState BS_WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState BS_GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState BS_DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState BS_ICE = Blocks.ICE.defaultBlockState();
    private static final BlockState BS_MOSS_BLOCK = Blocks.MOSS_BLOCK.defaultBlockState();
    private static final BlockState BS_CLAY = Blocks.CLAY.defaultBlockState();

    private static boolean freezesAtSeaLevel(Holder<Biome> biome, int x, int z, int seaLevel) {
        if (biome == null) return false;
        try {
            return biome.value().coldEnoughToSnow(new BlockPos(x, seaLevel, z));
        } catch (RuntimeException e) {
            return false;
        }
    }
    private static final BlockState BS_KELP_PLANT = Blocks.KELP_PLANT.defaultBlockState();
    private static final BlockState BS_SEAGRASS = Blocks.SEAGRASS.defaultBlockState();

    private static final int SUBSURFACE_DEPTH = 3;
    private static final double LAYER2_NOISE_MARGIN = 18.0;
    private static final double LAYER3_NOISE_MARGIN = 32.0;
    private static final double LAYER4_NOISE_MARGIN = 8.0;

    private AeroColumnModel() {}

    public record Span(
            int bottomY,
            int topY,
            BlockState state,
            @Nullable String biomeName,
            @Nullable Holder<Biome> biomeHolder
    ) {
        public Span(int bottomY, int topY, BlockState state) {
            this(bottomY, topY, state, null, null);
        }

        public Span(int bottomY, int topY, BlockState state, @Nullable String biomeName) {
            this(bottomY, topY, state, biomeName, null);
        }
    }

    public static List<Span> buildSpans(
            int x, int z,
            int minY, int levelMax,
            @Nullable Layer1TerrainGenerator layer1Terrain,
            @Nullable LowerIslandGenerator lowerIslands,
            @Nullable HighIslandGenerator highIslands,
            @Nullable UpperIslandGenerator upperIslands,
            @Nullable AeroBiomeSource aeroBiomeSource,
            boolean sampleBiomes
    ) {
        return buildSpans(x, z, minY, levelMax, layer1Terrain, lowerIslands, highIslands,
                upperIslands, aeroBiomeSource, sampleBiomes, null);
    }

    public static List<Span> buildSpans(
            int x, int z,
            int minY, int levelMax,
            @Nullable Layer1TerrainGenerator layer1Terrain,
            @Nullable LowerIslandGenerator lowerIslands,
            @Nullable HighIslandGenerator highIslands,
            @Nullable UpperIslandGenerator upperIslands,
            @Nullable AeroBiomeSource aeroBiomeSource,
            boolean sampleBiomes,
            @Nullable Layer1ColumnCache columnCache
    ) {
        List<Span> spans = new ArrayList<>(8);

        final AeroBiomeSource.ColumnBiomes biomes = sampleBiomes && aeroBiomeSource != null
                ? aeroBiomeSource.columnBiomes(x, z) : AeroBiomeSource.ColumnBiomes.NONE;
        final String layer1BiomeName = biomes.layer1Name();
        final Holder<Biome> layer1BiomeHolder = biomes.layer1Holder();

        if (layer1Terrain != null && minY <= Layer1TerrainGenerator.MAX_Y) {
            int surfaceY;
            int seaLevel = Layer1TerrainGenerator.SEA_LEVEL;
            boolean hasCave;
            int caveTop;
            int caveBottom;
            int lushAirTop;
            int lushFloor;
            AeroCenote.Column cenote;
            boolean onPlateau;

            if (columnCache != null && columnCache.isForChunk(x >> 4, z >> 4)) {
                int idx = ((x & 15) << 4) | (z & 15);
                surfaceY = columnCache.surfaceY[idx];
                onPlateau = columnCache.plateau[idx];
                hasCave = surfaceY >= seaLevel;
                caveTop = hasCave ? columnCache.caveTop[idx] : Integer.MIN_VALUE;
                caveBottom = hasCave ? columnCache.caveBottom[idx] : Integer.MAX_VALUE;
                lushAirTop = columnCache.lushAirTop[idx];
                lushFloor = columnCache.lushFloor[idx];
                cenote = columnCache.cenote[idx];
            } else {
                boolean[] plateauFlag = new boolean[1];
                surfaceY = layer1Terrain.getHeight(x, z, plateauFlag);
                onPlateau = plateauFlag[0];
                hasCave = surfaceY >= seaLevel;
                caveTop = hasCave ? layer1Terrain.computeCaveTop(x, z) : Integer.MIN_VALUE;
                caveBottom = hasCave ? layer1Terrain.computeCaveBottom(x, z) : Integer.MAX_VALUE;
                lushAirTop = layer1Terrain.lushAirTop(x, z, surfaceY);
                lushFloor = lushAirTop != Layer1TerrainGenerator.LUSH_NONE ? layer1Terrain.lushFloorY(x, z) : Layer1TerrainGenerator.LUSH_NONE;
                cenote = layer1Terrain.cenoteColumn(x, z);
            }
            boolean lush = lushAirTop != Layer1TerrainGenerator.LUSH_NONE;
            boolean hasCenote = cenote != null;

            int stoneTop = Math.min(surfaceY, levelMax);
            boolean plateau = surfaceY >= seaLevel && onPlateau;
            Layer1TerrainGenerator.BiomeSurfaceInfo surfaceInfo = plateau ? Layer1TerrainGenerator.PLATEAU_SURFACE
                    : Layer1TerrainGenerator.surfaceInfoForBiomeName(layer1BiomeName);
            Layer1TerrainGenerator.SurfaceBlocks surface = null;
            if (stoneTop >= minY && stoneTop == surfaceY) {
                surface = Layer1TerrainGenerator.surfaceBlocks(surfaceInfo, surfaceY);
            }
            if (stoneTop >= minY) {
                if (hasCave && caveBottom <= caveTop) {
                    int lowerTop = Math.min(caveBottom - 1, stoneTop);
                    if (lowerTop >= minY) {
                        String lowerBiome = layer1BiomeName;
                        Holder<Biome> lowerHolder = layer1BiomeHolder;
                        if (sampleBiomes && aeroBiomeSource != null && aeroBiomeSource.isDeepDark(x, z)) {
                            lowerBiome = "aeroworld:deep_dark";
                            lowerHolder = aeroBiomeSource.findAeroBiome("deep_dark").orElse(layer1BiomeHolder);
                        }
                        spans.add(new Span(minY, lowerTop, BS_STONE, lowerBiome, lowerHolder));
                    }
                    int upperBottom = Math.max(caveTop + 1, minY);
                    if (stoneTop >= upperBottom) {
                        if (hasCenote) {
                            addCenoteColumn(spans, upperBottom, stoneTop, cenote, surface, surfaceInfo, layer1BiomeName, layer1BiomeHolder);
                        } else if (lush) {
                            addLushColumn(spans, upperBottom, stoneTop, surfaceY, lushAirTop, lushFloor,
                                    layer1Terrain.lushVineLength(x, z, lushAirTop, lushFloor),
                                    surface, layer1BiomeName, layer1BiomeHolder);
                        } else {
                            addSurfaceColumn(spans, upperBottom, stoneTop, BS_STONE, surface, surfaceInfo, layer1BiomeName, layer1BiomeHolder);
                        }
                    }
                } else if (hasCenote) {
                    addCenoteColumn(spans, minY, stoneTop, cenote, surface, surfaceInfo, layer1BiomeName, layer1BiomeHolder);
                } else if (lush) {
                    addLushColumn(spans, minY, stoneTop, surfaceY, lushAirTop, lushFloor,
                            layer1Terrain.lushVineLength(x, z, lushAirTop, lushFloor),
                            surface, layer1BiomeName, layer1BiomeHolder);
                } else {
                    addSurfaceColumn(spans, minY, stoneTop, BS_STONE, surface, surfaceInfo, layer1BiomeName, layer1BiomeHolder);
                }

                if (!plateau && !hasCenote && stoneTop == surfaceY && surfaceY >= seaLevel
                        && surfaceInfo.type() == Layer1TerrainGenerator.SurfaceType.FARMLAND
                        && surfaceY + 1 >= minY && surfaceY + 1 <= levelMax) {
                    spans.add(new Span(surfaceY + 1, surfaceY + 1, Layer1TerrainGenerator.BS_WHEAT, layer1BiomeName, layer1BiomeHolder));
                }

                if (sampleBiomes && !plateau && !hasCenote && stoneTop == surfaceY && surfaceY >= seaLevel) {
                    AeroTreeCover.TreeSpans tree = AeroTreeCover.sampleLayer1(
                            layer1Terrain.getSeed(), x, z, surfaceY, layer1BiomeName, layer1Terrain);
                    if (tree != null) {
                        if (tree.hasTrunk()) {
                            int tb = Math.max(minY, tree.trunkBottom());
                            int tt = Math.min(levelMax, tree.trunkTop());
                            if (tt >= tb) {
                                spans.add(new Span(tb, tt, tree.log(), layer1BiomeName, layer1BiomeHolder));
                            }
                        }
                        if (tree.hasCanopy()) {
                            int cb = Math.max(minY, tree.canopyBottom());
                            int ct = Math.min(levelMax, tree.canopyTop());
                            if (ct >= cb) {
                                spans.add(new Span(cb, ct, tree.leaves(), layer1BiomeName, layer1BiomeHolder));
                            }
                        }
                    }
                }
            }

            if (surfaceY < seaLevel) {
                int waterBottom = Math.max(surfaceY + 1, minY);
                int waterTop = Math.min(seaLevel, levelMax);
                if (waterTop >= waterBottom) {
                    boolean frozen = surfaceInfo.isFrozenOcean();

                    int vegHeight = layer1Terrain.sampleKelpHeight(x, z, surfaceY, frozen);
                    int vegBottom = waterBottom;
                    int vegTop = Math.min(surfaceY + vegHeight, waterTop - 1);
                    if (vegHeight > 0 && vegTop >= vegBottom) {
                        BlockState vegBlock = vegHeight == 1 ? BS_SEAGRASS : BS_KELP_PLANT;
                        spans.add(new Span(vegBottom, vegTop, vegBlock, layer1BiomeName, layer1BiomeHolder));
                        waterBottom = vegTop + 1;
                    }

                    boolean iceTop = frozen || freezesAtSeaLevel(layer1BiomeHolder, x, z, seaLevel);
                    if (iceTop && waterTop == seaLevel) {
                        if (waterTop > waterBottom) {
                            spans.add(new Span(waterBottom, waterTop - 1, BS_WATER, layer1BiomeName, layer1BiomeHolder));
                        }
                        spans.add(new Span(waterTop, waterTop, BS_ICE, layer1BiomeName, layer1BiomeHolder));
                    } else if (waterTop >= waterBottom) {
                        spans.add(new Span(waterBottom, waterTop, BS_WATER, layer1BiomeName, layer1BiomeHolder));
                    }
                }
            }
        }

        if (lowerIslands != null && levelMax >= LowerIslandGenerator.LAYER_MIN_Y) {
            int chunkX = x >> 4, chunkZ = z >> 4;
            LongArrayList centres = lowerIslands.getCachedIslandCentresForChunk(chunkX, chunkZ);
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = lowerIslands.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = x - d.cx, dz = z - d.cz;
                double reach = d.radius + LAYER2_NOISE_MARGIN;
                if (dx * dx + dz * dz >= reach * reach) continue;

                int isBottom = lowerIslands.getDeformedBottomY(x, z, d);
                if (isBottom > d.topY) continue;
                int isTop = d.topY;

                int bY = Math.max(isBottom, minY);
                int tY = Math.min(isTop, levelMax);
                if (tY >= bY) {
                    Layer1TerrainGenerator.SurfaceBlocks grass = isTop <= levelMax
                            ? new Layer1TerrainGenerator.SurfaceBlocks(BS_GRASS, BS_DIRT) : null;
                    addSurfaceColumn(spans, bY, tY, BS_STONE, grass, biomes.islandName(), biomes.islandHolder());

                    if (sampleBiomes && isTop <= levelMax) {
                        AeroTreeCover.TreeSpans tree = lowerIslands.sampleTreeColumn(x, z, d, isTop);
                        if (tree != null) {
                            if (tree.hasTrunk()) {
                                int tb = Math.max(minY, tree.trunkBottom());
                                int tt = Math.min(levelMax, tree.trunkTop());
                                if (tt >= tb) {
                                    spans.add(new Span(tb, tt, tree.log(), biomes.islandName(), biomes.islandHolder()));
                                }
                            }
                            if (tree.hasCanopy()) {
                                int cb = Math.max(minY, tree.canopyBottom());
                                int ct = Math.min(levelMax, tree.canopyTop());
                                if (ct >= cb) {
                                    spans.add(new Span(cb, ct, tree.leaves(), biomes.islandName(), biomes.islandHolder()));
                                }
                            }
                        }
                    }
                }
            }
            final int bridgeMinY = minY, bridgeMaxY = levelMax;
            lowerIslands.collectBridgeBlocks(x, z, centres, (wy, block) -> {
                if (wy >= bridgeMinY && wy <= bridgeMaxY) {
                    spans.add(new Span(wy, wy, block, biomes.islandName(), biomes.islandHolder()));
                }
            });
        }

        if (highIslands != null && levelMax >= HighIslandGenerator.LAYER_MIN_Y) {
            int chunkX = x >> 4, chunkZ = z >> 4;
            LongArrayList centres = highIslands.getCachedIslandCentresForChunk(chunkX, chunkZ);
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = highIslands.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = x - d.cx, dz = z - d.cz;
                double reach = d.getEffectiveRadius() + LAYER3_NOISE_MARGIN;
                if (dx * dx + dz * dz >= reach * reach) continue;

                int bodyTop = highIslands.getEllipsoidTopY(x, z, d);
                int bodyBottom = highIslands.getEllipsoidBottomY(x, z, d);

                if (d.bodyType == BodyType.PLANET) {
                    int[] ring = highIslands.getRingYRange(x, z, d);
                    if (ring != null) {
                        int rb = Math.max(ring[0], minY);
                        int rt = Math.min(ring[1], levelMax);
                        if (rt >= rb) {
                            spans.add(new Span(rb, rt, HighIslandGenerator.BS_ASTEROID, biomes.islandName(), biomes.islandHolder()));
                        }
                    }
                }
                if (bodyTop < bodyBottom) continue;

                int cavityBottom = Integer.MAX_VALUE, cavityTop = Integer.MIN_VALUE;
                if (d.bodyType == BodyType.METEORITE) {
                    cavityBottom = highIslands.getMeteoriteCavityBottomY(x, z, d);
                    cavityTop = highIslands.getMeteoriteCavityTopY(x, z, d);
                }
                if (cavityBottom <= cavityTop) {
                    int fb = Math.max(bodyBottom, minY), ft = Math.min(cavityBottom - 1, levelMax);
                    if (ft >= fb) spans.add(new Span(fb, ft, BS_STONE, biomes.islandName(), biomes.islandHolder()));
                    int cb = Math.max(cavityTop + 1, minY), ct = Math.min(bodyTop, levelMax);
                    if (ct >= cb) spans.add(new Span(cb, ct, BS_STONE, biomes.islandName(), biomes.islandHolder()));
                } else {
                    int bY = Math.max(bodyBottom, minY);
                    int tY = Math.min(bodyTop, levelMax);
                    if (tY >= bY) {
                        spans.add(new Span(bY, tY, BS_STONE, biomes.islandName(), biomes.islandHolder()));
                    }
                }
                AeroStructureCover.StructureColumn city = AeroStructureCover.sampleLayer3PlanetStructure(
                        x, z, d, highIslands);
                if (city != null) {
                    int sb = Math.max(minY, city.bottomY());
                    int st = Math.min(levelMax, city.topY());
                    if (st >= sb) {
                        spans.add(new Span(sb, st, city.state(), biomes.islandName(), biomes.islandHolder()));
                    }
                }
            }
        }


        if (upperIslands != null && levelMax >= UpperIslandGenerator.LAYER_MIN_Y) {
            int chunkX = x >> 4, chunkZ = z >> 4;
            LongArrayList centres = upperIslands.getCachedIslandCentresForChunk(chunkX, chunkZ);
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = upperIslands.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = x - d.cx, dz = z - d.cz;
                double reach = d.radius + LAYER4_NOISE_MARGIN;
                if (dx * dx + dz * dz < reach * reach) {
                    int capTop = upperIslands.getCapTopY(x, z, d);
                    int capBottom = upperIslands.getCapBottomY(x, z, d);
                    int bY = Math.max(capBottom, minY);
                    int tY = Math.min(capTop, levelMax);
                    if (capTop >= capBottom && tY >= bY) {
                        spans.add(new Span(bY, tY, BS_STONE, biomes.islandName(), biomes.islandHolder()));
                    }
                }

                List<int[]> tentacles = upperIslands.getTentacleYRanges(x, z, d);
                if (tentacles != null) {
                    for (int[] r : tentacles) {
                        int tb = Math.max(r[0], minY);
                        int tt = Math.min(r[1], levelMax);
                        if (tt >= tb) {
                            spans.add(new Span(tb, tt, BS_STONE, biomes.islandName(), biomes.islandHolder()));
                        }
                    }
                }
            }
        }

        return mergeSpans(spans);
    }

    private static void addLushColumn(List<Span> spans, int from, int stoneTop, int surfaceY, int airTop, int floorY,
                                      int vineLen, @Nullable Layer1TerrainGenerator.SurfaceBlocks surface,
                                      @Nullable String biomeName, @Nullable Holder<Biome> biomeHolder) {
        boolean wet = Layer1TerrainGenerator.lushIsWet(floorY);
        if (wet) {
            addClamped(spans, from, stoneTop, from, floorY - 2, BS_STONE, biomeName, biomeHolder);
            addClamped(spans, from, stoneTop, floorY - 1, floorY, BS_CLAY, biomeName, biomeHolder);
            addClamped(spans, from, stoneTop, floorY + 1, Layer1TerrainGenerator.LUSH_WATER_Y, BS_WATER, biomeName, biomeHolder);
        } else {
            addClamped(spans, from, stoneTop, from, floorY - 1, BS_STONE, biomeName, biomeHolder);
            addClamped(spans, from, stoneTop, floorY, floorY, BS_MOSS_BLOCK, biomeName, biomeHolder);
        }
        if (vineLen > 0) {
            addClamped(spans, from, stoneTop, airTop - vineLen + 1, airTop, Layer1TerrainGenerator.BS_VINE_PLANT_BERRIES,
                    biomeName, biomeHolder);
        }
        addClamped(spans, from, stoneTop, airTop + 1, airTop + 1, BS_MOSS_BLOCK, biomeName, biomeHolder);
        if (surface != null) {
            addClamped(spans, from, stoneTop, airTop + 2, surfaceY - 2, BS_STONE, biomeName, biomeHolder);
            addClamped(spans, from, stoneTop, surfaceY - 1, surfaceY - 1, surface.under(), biomeName, biomeHolder);
            addClamped(spans, from, stoneTop, surfaceY, surfaceY, surface.top(), biomeName, biomeHolder);
        } else {
            addClamped(spans, from, stoneTop, airTop + 2, surfaceY, BS_STONE, biomeName, biomeHolder);
        }
    }

    private static void addCenoteColumn(List<Span> spans, int from, int stoneTop, AeroCenote.Column c,
                                        @Nullable Layer1TerrainGenerator.SurfaceBlocks surface,
                                        @Nullable Layer1TerrainGenerator.BiomeSurfaceInfo info,
                                        @Nullable String biomeName, @Nullable Holder<Biome> biomeHolder) {
        addClamped(spans, from, stoneTop, from, c.clayLo() - 1, BS_STONE, biomeName, biomeHolder);
        addClamped(spans, from, stoneTop, c.clayLo(), c.airLo() - 1, BS_CLAY, biomeName, biomeHolder);
        addClamped(spans, from, stoneTop, c.airLo(), Math.min(c.waterY(), c.airHi()), BS_WATER, biomeName, biomeHolder);
        if (c.airHi() == AeroCenote.OPEN) return;
        addClamped(spans, from, stoneTop, c.airHi() + 1, c.clayHi(), BS_CLAY, biomeName, biomeHolder);
        int bottom = Math.max(c.clayHi() + 1, from);
        if (stoneTop >= bottom) addSurfaceColumn(spans, bottom, stoneTop, BS_STONE, surface, info, biomeName, biomeHolder);
    }

    private static void addClamped(List<Span> spans, int from, int top, int lo, int hi, BlockState state,
                                   @Nullable String biomeName, @Nullable Holder<Biome> biomeHolder) {
        int b = Math.max(lo, from);
        int t = Math.min(hi, top);
        if (t >= b) spans.add(new Span(b, t, state, biomeName, biomeHolder));
    }

    private static void addSurfaceColumn(List<Span> spans, int bottom, int top, BlockState base,
                                         @Nullable Layer1TerrainGenerator.SurfaceBlocks surface,
                                         @Nullable String biomeName, @Nullable Holder<Biome> biomeHolder) {
        addSurfaceColumn(spans, bottom, top, base, surface, null, biomeName, biomeHolder);
    }

    private static void addSurfaceColumn(List<Span> spans, int bottom, int top, BlockState base,
                                         @Nullable Layer1TerrainGenerator.SurfaceBlocks surface,
                                         @Nullable Layer1TerrainGenerator.BiomeSurfaceInfo info,
                                         @Nullable String biomeName, @Nullable Holder<Biome> biomeHolder) {
        if (surface == null) {
            spans.add(new Span(bottom, top, base, biomeName, biomeHolder));
            return;
        }
        boolean isBadlands = info != null && info.type() == Layer1TerrainGenerator.SurfaceType.BADLANDS;
        boolean isStoneBands = info != null && (info.type() == Layer1TerrainGenerator.SurfaceType.STONY
                || info.type() == Layer1TerrainGenerator.SurfaceType.KARST
                || info.type() == Layer1TerrainGenerator.SurfaceType.STRATA);
        int depth = isBadlands ? 15 : (isStoneBands ? 8 : SUBSURFACE_DEPTH);
        int underBottom = Math.max(bottom, top - depth);

        if (underBottom - 1 >= bottom) {
            spans.add(new Span(bottom, underBottom - 1, base, biomeName, biomeHolder));
        }
        if (top - 1 >= underBottom) {
            spans.add(new Span(underBottom, top - 1, surface.under(), biomeName, biomeHolder));
        }
        spans.add(new Span(top, top, surface.top(), biomeName, biomeHolder));
    }

    public static List<Span> mergeSpans(List<Span> spans) {
        if (spans.size() <= 1) return spans;

        spans.sort((a, b) -> Integer.compare(a.bottomY(), b.bottomY()));
        List<Span> merged = new ArrayList<>(spans.size());
        Span cur = spans.get(0);

        for (int i = 1; i < spans.size(); i++) {
            Span next = spans.get(i);
            boolean sameState = cur.state().equals(next.state());
            boolean sameBiome = java.util.Objects.equals(cur.biomeName(), next.biomeName());

            if (next.bottomY() <= cur.topY() + 1 && sameState && sameBiome) {
                cur = new Span(
                        cur.bottomY(),
                        Math.max(cur.topY(), next.topY()),
                        cur.state(),
                        cur.biomeName(),
                        cur.biomeHolder()
                );
            } else {
                merged.add(cur);
                cur = next;
            }
        }
        merged.add(cur);
        return merged;
    }

    public static int getBaseHeight(
            int x, int z,
            Heightmap.Types type,
            int minY, int levelMax,
            @Nullable Layer1TerrainGenerator layer1Terrain,
            @Nullable LowerIslandGenerator lowerIslands,
            @Nullable HighIslandGenerator highIslands,
            @Nullable UpperIslandGenerator upperIslands
    ) {
        int chunkX = x >> 4, chunkZ = z >> 4;

        if (upperIslands != null && levelMax >= UpperIslandGenerator.LAYER_MIN_Y) {
            LongArrayList centres = upperIslands.getCachedIslandCentresForChunk(chunkX, chunkZ);
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = upperIslands.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = x - d.cx, dz = z - d.cz;
                if (dx * dx + dz * dz <= d.radius * d.radius) return d.topY + 1;
            }
        }

        if (highIslands != null && levelMax >= HighIslandGenerator.LAYER_MIN_Y) {
            LongArrayList centres = highIslands.getCachedIslandCentresForChunk(chunkX, chunkZ);
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = highIslands.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = x - d.cx, dz = z - d.cz;
                double effR = d.getEffectiveRadius();
                if (dx * dx + dz * dz <= effR * effR) return d.topY + 1;
            }
        }

        if (lowerIslands != null && levelMax >= LowerIslandGenerator.LAYER_MIN_Y) {
            LongArrayList centres = lowerIslands.getCachedIslandCentresForChunk(chunkX, chunkZ);
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = lowerIslands.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = x - d.cx, dz = z - d.cz;
                if (dx * dx + dz * dz <= d.radius * d.radius) return d.topY + 1;
            }
        }

        if (layer1Terrain != null) {
            if (type == Heightmap.Types.OCEAN_FLOOR || type == Heightmap.Types.OCEAN_FLOOR_WG) {
                return layer1Terrain.getHeight(x, z);
            } else {
                return layer1Terrain.getTopmostHeight(x, z);
            }
        }

        return Layer1TerrainGenerator.SEA_LEVEL;
    }
}