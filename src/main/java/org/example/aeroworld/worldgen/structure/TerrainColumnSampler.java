package org.example.aeroworld.worldgen.structure;

import org.example.aeroworld.worldgen.cache.ChunkIslandCache;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.layer.HighIslandGenerator;
import org.example.aeroworld.worldgen.layer.Layer1FlatGenerator;
import org.example.aeroworld.worldgen.layer.LowerIslandGenerator;
import org.example.aeroworld.worldgen.layer.UpperIslandGenerator;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.HashMap;
import java.util.Map;

public final class TerrainColumnSampler {

    private static final int SUPPORT_SCAN_DEPTH = 24;

    public static final int SAMPLE_GRID_STEP = 8;

    private static final int SKY_NEARBY_RADIUS = 96;
    private static final int SKY_NEARBY_STEP   = 16;

    private static final int SKY_MIN_CLEARANCE = 8;

    private final Layer1FlatGenerator  layer1;
    private final LowerIslandGenerator layer2;
    private final HighIslandGenerator  layer3;
    private final UpperIslandGenerator layer4;

    private final net.minecraft.world.level.WorldGenLevel realLevel;

    private final ChunkIslandCache sharedChunkCache;

    private final Map<Long, Boolean> supportCache = new HashMap<>();
    private final Map<Long, Integer> topYCache    = new HashMap<>();

    public TerrainColumnSampler(Layer1FlatGenerator  layer1,
                                LowerIslandGenerator layer2,
                                HighIslandGenerator  layer3,
                                UpperIslandGenerator layer4,
                                ChunkIslandCache     sharedChunkCache,
                                StructureSupportValidator.Layer1HeightSampler heightSampler) {
        this(layer1, layer2, layer3, layer4, sharedChunkCache, null, heightSampler);
    }

    private final StructureSupportValidator.Layer1HeightSampler heightSampler;

    public TerrainColumnSampler(Layer1FlatGenerator  layer1,
                                LowerIslandGenerator layer2,
                                HighIslandGenerator  layer3,
                                UpperIslandGenerator layer4,
                                ChunkIslandCache     sharedChunkCache,
                                net.minecraft.world.level.WorldGenLevel realLevel,
                                StructureSupportValidator.Layer1HeightSampler heightSampler) {
        this.layer1            = layer1;
        this.layer2           = layer2;
        this.layer3           = layer3;
        this.layer4           = layer4;
        this.sharedChunkCache = sharedChunkCache;
        this.realLevel        = realLevel;
        this.heightSampler    = heightSampler;
    }


    public int groundHeightAt(int wx, int wz) {
        return heightSampler.getHeight(wx, wz, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG);
    }

    public boolean hasSolidBelow(int wx, int wz, int fromY) {
        long key = packKey(wx, wz, fromY);
        return supportCache.computeIfAbsent(key, k -> computeHasSolid(wx, wz, fromY));
    }

    public boolean isWaterCoveredAt(int wx, int wz, int atY) {
        if (realLevel != null && isChunkGenerated(wx, wz)) {
            try {
                net.minecraft.world.level.block.state.BlockState state =
                        realLevel.getBlockState(new net.minecraft.core.BlockPos(wx, atY, wz));
                return state.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
            } catch (RuntimeException e) {
            }
        }
        int ground = heightSampler.getHeight(wx, wz, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG);
        int top    = heightSampler.getHeight(wx, wz, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG);
        return top > ground && atY > ground && atY <= top;
    }

    private boolean isChunkGenerated(int wx, int wz) {
        if (realLevel == null) return false;
        try {
            net.minecraft.world.level.chunk.ChunkAccess ca = realLevel.getChunk(wx >> 4, wz >> 4,
                    net.minecraft.world.level.chunk.status.ChunkStatus.EMPTY, false);
            if (ca == null) return false;
            return ca.getPersistedStatus().isOrAfter(
                    net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public int getIslandTopY(int wx, int wz) {
        long key = packKey(wx, wz, 0);
        return topYCache.computeIfAbsent(key, k -> computeIslandTopY(wx, wz));
    }

    public int countNearbyIslands(int cx, int cz) {
        int count = 0;
        for (int x = cx - SKY_NEARBY_RADIUS; x <= cx + SKY_NEARBY_RADIUS; x += SKY_NEARBY_STEP) {
            for (int z = cz - SKY_NEARBY_RADIUS; z <= cz + SKY_NEARBY_RADIUS; z += SKY_NEARBY_STEP) {
                if (getIslandTopY(x, z) >= 0) count++;
            }
        }
        return count;
    }

    public boolean hasCollision(int wx, int wz, int structureMinY) {
        int topY = getIslandTopY(wx, wz);
        if (topY < 0) return false;
        return structureMinY - topY < SKY_MIN_CLEARANCE;
    }

    public int resolveActualLayer(int wx, int wz) {
        int chunkX = wx >> 4;
        int chunkZ = wz >> 4;

        {
            LongArrayList centres = sharedChunkCache.get(
                    LowerIslandGenerator.LAYER_ID, chunkX, chunkZ,
                    key -> layer2.getPlacer().getIslandCentresForChunk(
                            chunkX, chunkZ, layer2.getSearchRadius()));
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = layer2.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = wx - d.cx, dz = wz - d.cz;
                if (dx * dx + dz * dz <= d.radius * d.radius) {
                    return 2;
                }
            }
        }

        {
            LongArrayList centres = sharedChunkCache.get(
                    HighIslandGenerator.LAYER_ID, chunkX, chunkZ,
                    key -> layer3.getPlacer().getIslandCentresForChunk(
                            chunkX, chunkZ, layer3.getSearchRadius()));
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = layer3.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double effR = (d.ellipsoidAxes != null)
                        ? Math.max(d.ellipsoidAxes[0], d.ellipsoidAxes[2])
                        : d.radius;
                double dx = wx - d.cx, dz = wz - d.cz;
                if (dx * dx + dz * dz <= effR * effR) {
                    return 3;
                }
            }
        }

        {
            LongArrayList centres = sharedChunkCache.get(
                    UpperIslandGenerator.LAYER_ID, chunkX, chunkZ,
                    key -> layer4.getPlacer().getIslandCentresForChunk(
                            chunkX, chunkZ, layer4.getSearchRadius()));
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = layer4.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = wx - d.cx, dz = wz - d.cz;
                if (dx * dx + dz * dz <= d.radius * d.radius) {
                    return 4;
                }
            }
        }

        int surfY = heightSampler.getHeight(wx, wz, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG);
        if (isSolidAt(wx, surfY, wz, 1)) {
            return 1;
        }

        return -1;
    }


    private boolean computeHasSolid(int wx, int wz, int fromY) {
        int layer = getLayerForY(fromY);
        int minY = fromY - SUPPORT_SCAN_DEPTH;

        switch (layer) {
            case 2: return hasLayer2SolidInRange(wx, wz, minY, fromY);
            case 3: return hasLayer3SolidInRange(wx, wz, minY, fromY);
            case 4: return hasLayer4SolidInRange(wx, wz, minY, fromY);
            case 1:
            default:
                if (realLevel != null && isChunkGenerated(wx, wz)) {
                    for (int y = fromY; y >= minY; y--) {
                        if (isSolidAt(wx, y, wz, 1)) return true;
                    }
                    return false;
                }
                int oceanFloorY = heightSampler.getHeight(wx, wz, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG);
                return oceanFloorY >= minY && fromY >= Layer1FlatGenerator.LAYER_MIN_Y && oceanFloorY >= Layer1FlatGenerator.LAYER_MIN_Y;
        }
    }

    private boolean hasLayer2SolidInRange(int wx, int wz, int minY, int maxY) {
        if (maxY < LowerIslandGenerator.LAYER_MIN_Y || minY > LowerIslandGenerator.LAYER_MAX_Y) return false;
        int chunkX = wx >> 4, chunkZ = wz >> 4;
        LongArrayList centres = sharedChunkCache.get(
                LowerIslandGenerator.LAYER_ID, chunkX, chunkZ,
                key -> layer2.getPlacer().getIslandCentresForChunk(
                        chunkX, chunkZ, layer2.getSearchRadius()));
        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            IslandData d = layer2.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
            if (minY > d.topY || maxY < d.bottomY) continue;
            double dx = wx - d.cx, dz = wz - d.cz;
            double distSq = dx * dx + dz * dz;
            if (distSq > d.radius * d.radius) continue;

            int testY = Math.min(maxY, d.topY);
            double t = (double) (testY - d.bottomY) / (double) Math.max(1, d.topY - d.bottomY);
            double coneR = d.radius * Math.max(0.1, t);
            if (distSq <= coneR * coneR) return true;
        }
        return false;
    }

    private boolean hasLayer3SolidInRange(int wx, int wz, int minY, int maxY) {
        if (maxY < HighIslandGenerator.LAYER_MIN_Y || minY > HighIslandGenerator.LAYER_MAX_Y) return false;
        int chunkX = wx >> 4, chunkZ = wz >> 4;
        LongArrayList centres = sharedChunkCache.get(
                HighIslandGenerator.LAYER_ID, chunkX, chunkZ,
                key -> layer3.getPlacer().getIslandCentresForChunk(
                        chunkX, chunkZ, layer3.getSearchRadius()));
        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            IslandData d = layer3.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
            if (minY > d.topY || maxY < d.bottomY) continue;
            double ax = (d.ellipsoidAxes != null) ? d.ellipsoidAxes[0] : d.radius;
            double ay = (d.ellipsoidAxes != null) ? d.ellipsoidAxes[1] : (d.topY - d.bottomY) * 0.5;
            double az = (d.ellipsoidAxes != null) ? d.ellipsoidAxes[2] : d.radius;
            double cy = (d.topY + d.bottomY) * 0.5;

            double dx = (wx - d.cx) / Math.max(1.0, ax);
            double dz = (wz - d.cz) / Math.max(1.0, az);
            double horiz = dx * dx + dz * dz;
            if (horiz > 1.0) continue;

            int testY = Math.max(minY, Math.min(maxY, (int) Math.round(cy)));
            double dy = (testY - cy) / Math.max(1.0, ay);
            if (horiz + dy * dy <= 1.0) return true;
        }
        return false;
    }

    private boolean hasLayer4SolidInRange(int wx, int wz, int minY, int maxY) {
        if (maxY < UpperIslandGenerator.LAYER_MIN_Y || minY > UpperIslandGenerator.LAYER_MAX_Y) return false;
        int chunkX = wx >> 4, chunkZ = wz >> 4;
        LongArrayList centres = sharedChunkCache.get(
                UpperIslandGenerator.LAYER_ID, chunkX, chunkZ,
                key -> layer4.getPlacer().getIslandCentresForChunk(
                        chunkX, chunkZ, layer4.getSearchRadius()));
        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            IslandData d = layer4.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
            if (minY > d.topY || maxY < d.bottomY) continue;
            double dx = wx - d.cx, dz = wz - d.cz;
            if (dx * dx + dz * dz <= d.radius * d.radius) return true;
        }
        return false;
    }

    private int computeIslandTopY(int wx, int wz) {
        int chunkX = wx >> 4;
        int chunkZ = wz >> 4;

        {
            LongArrayList centres = sharedChunkCache.get(
                    LowerIslandGenerator.LAYER_ID, chunkX, chunkZ,
                    key -> layer2.getPlacer().getIslandCentresForChunk(
                            chunkX, chunkZ, layer2.getSearchRadius()));
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = layer2.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = wx - d.cx, dz = wz - d.cz;
                if (dx * dx + dz * dz <= d.radius * d.radius) {
                    return d.topY;
                }
            }
        }

        {
            LongArrayList centres = sharedChunkCache.get(
                    HighIslandGenerator.LAYER_ID, chunkX, chunkZ,
                    key -> layer3.getPlacer().getIslandCentresForChunk(
                            chunkX, chunkZ, layer3.getSearchRadius()));
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = layer3.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double effR = (d.ellipsoidAxes != null)
                        ? Math.max(d.ellipsoidAxes[0], d.ellipsoidAxes[2])
                        : d.radius;
                double dx = wx - d.cx, dz = wz - d.cz;
                if (dx * dx + dz * dz <= effR * effR) {
                    return d.topY;
                }
            }
        }

        {
            LongArrayList centres = sharedChunkCache.get(
                    UpperIslandGenerator.LAYER_ID, chunkX, chunkZ,
                    key -> layer4.getPlacer().getIslandCentresForChunk(
                            chunkX, chunkZ, layer4.getSearchRadius()));
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                IslandData d = layer4.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
                double dx = wx - d.cx, dz = wz - d.cz;
                if (dx * dx + dz * dz <= d.radius * d.radius) {
                    return d.topY;
                }
            }
        }

        int surfY = heightSampler.getHeight(wx, wz, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG);
        if (isSolidAt(wx, surfY, wz, 1)) {
            return surfY;
        }

        return -1;
    }

    private boolean isSolidAt(int wx, int y, int wz, int layer) {
        switch (layer) {
            case 1: {
                if (realLevel != null && isChunkGenerated(wx, wz)) {
                    try {
                        net.minecraft.world.level.block.state.BlockState state =
                                realLevel.getBlockState(new net.minecraft.core.BlockPos(wx, y, wz));
                        return !state.isAir() && !state.getFluidState().is(net.minecraft.tags.FluidTags.WATER)
                                && y >= Layer1FlatGenerator.LAYER_MIN_Y;
                    } catch (RuntimeException e) {
                    }
                }
                return y <= heightSampler.getHeight(wx, wz, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG) && y >= Layer1FlatGenerator.LAYER_MIN_Y;
            }
            case 2: return isLayer2Solid(wx, y, wz);
            case 3: return isLayer3Solid(wx, y, wz);
            case 4: return isLayer4Solid(wx, y, wz);
            default: return false;
        }
    }

    private boolean isLayer2Solid(int wx, int y, int wz) {
        if (y < LowerIslandGenerator.LAYER_MIN_Y || y > LowerIslandGenerator.LAYER_MAX_Y) return false;
        int chunkX = wx >> 4, chunkZ = wz >> 4;
        LongArrayList centres = sharedChunkCache.get(
                LowerIslandGenerator.LAYER_ID, chunkX, chunkZ,
                key -> layer2.getPlacer().getIslandCentresForChunk(
                        chunkX, chunkZ, layer2.getSearchRadius()));
        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            IslandData d = layer2.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
            if (y < d.bottomY || y > d.topY) continue;
            double dx = wx - d.cx, dz = wz - d.cz;
            if (dx * dx + dz * dz <= d.radius * d.radius) return true;
        }
        return false;
    }

    private boolean isLayer3Solid(int wx, int y, int wz) {
        if (y < HighIslandGenerator.LAYER_MIN_Y || y > HighIslandGenerator.LAYER_MAX_Y) return false;
        int chunkX = wx >> 4, chunkZ = wz >> 4;
        LongArrayList centres = sharedChunkCache.get(
                HighIslandGenerator.LAYER_ID, chunkX, chunkZ,
                key -> layer3.getPlacer().getIslandCentresForChunk(
                        chunkX, chunkZ, layer3.getSearchRadius()));
        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            IslandData d = layer3.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
            if (y < d.bottomY || y > d.topY) continue;
            double effR = (d.ellipsoidAxes != null)
                    ? Math.max(d.ellipsoidAxes[0], d.ellipsoidAxes[2])
                    : d.radius;
            double dx = wx - d.cx, dz = wz - d.cz;
            if (dx * dx + dz * dz <= effR * effR) return true;
        }
        return false;
    }

    private boolean isLayer4Solid(int wx, int y, int wz) {
        if (y < UpperIslandGenerator.LAYER_MIN_Y || y > UpperIslandGenerator.LAYER_MAX_Y) return false;
        int chunkX = wx >> 4, chunkZ = wz >> 4;
        LongArrayList centres = sharedChunkCache.get(
                UpperIslandGenerator.LAYER_ID, chunkX, chunkZ,
                key -> layer4.getPlacer().getIslandCentresForChunk(
                        chunkX, chunkZ, layer4.getSearchRadius()));
        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            IslandData d = layer4.getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
            if (y < d.bottomY || y > d.topY) continue;
            double dx = wx - d.cx, dz = wz - d.cz;
            if (dx * dx + dz * dz <= d.radius * d.radius) return true;
        }
        return false;
    }

    private static int getLayerForY(int y) {
        if (y <= Layer1FlatGenerator.LAYER_MAX_Y) return 1;
        if (y <= 420)  return 2;
        if (y <= 1120) return 3;
        return 4;
    }

    private static long packKey(int x, int z, int y) {
        return ((long)(x & 0x1FFFFF) << 43)
                | ((long)(z & 0x1FFFFF) << 22)
                | (y & 0x3FFFFF);
    }
}