package org.example.aeroworld.worldgen.layer;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.tags.BlockTags;
import org.example.aeroworld.worldgen.cache.ChunkIslandCache;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.cache.IslandCache;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.noise.AeroNoise;
import org.example.aeroworld.worldgen.noise.IslandPlacer;
import org.example.aeroworld.worldgen.noise.IslandShape;
import org.example.aeroworld.worldgen.util.ChunkWriter;
import org.example.aeroworld.worldgen.util.ChunkAccessWriter;
import org.example.aeroworld.config.Layer2Settings;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.StampedLock;
import javax.annotation.Nullable;
import org.example.aeroworld.worldgen.column.AeroTreeCover;


public class LowerIslandGenerator implements LowerIslandGeneratorAccess {

    public static final int LAYER_MIN_Y   = 400;
    public static final int LAYER_MAX_Y   = 500;

    public static final int LAYER_ID = 0;

    private static final double NOISE_DEFORM  = 18.0;

    private static final double TREE_EDGE_BAND_START = 0.6;

    private static final double STALACTITE_THRESHOLD = 0.15;

    private static final BlockState BS_GRASS_BLOCK  = Blocks.GRASS_BLOCK    .defaultBlockState();
    private static final BlockState BS_DIRT         = Blocks.DIRT           .defaultBlockState();
    private static final BlockState BS_STONE        = Blocks.STONE          .defaultBlockState();
    private static final BlockState BS_OAK_LOG      = Blocks.OAK_LOG        .defaultBlockState();
    private static final BlockState BS_BIRCH_LOG    = Blocks.BIRCH_LOG      .defaultBlockState();
    private static final BlockState BS_OAK_LEAVES   = Blocks.OAK_LEAVES     .defaultBlockState();
    private static final BlockState BS_BIRCH_LEAVES = Blocks.BIRCH_LEAVES   .defaultBlockState();
    private static final BlockState BS_MANGROVE     = Blocks.MANGROVE_ROOTS .defaultBlockState();
    private static final BlockState BS_AMETHYST_BLOCK   = Blocks.AMETHYST_BLOCK.defaultBlockState();
    private static final BlockState BS_AMETHYST_CLUSTER = Blocks.AMETHYST_CLUSTER.defaultBlockState();
    private static final BlockState BS_DRIPSTONE_BLOCK = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
    private static final BlockState BS_DRIPSTONE_TIP_DOWN = Blocks.POINTED_DRIPSTONE.defaultBlockState()
            .setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN)
            .setValue(BlockStateProperties.DRIPSTONE_THICKNESS, DripstoneThickness.TIP);
    private static final BlockState BS_DRIPSTONE_FRUSTUM_DOWN = Blocks.POINTED_DRIPSTONE.defaultBlockState()
            .setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN)
            .setValue(BlockStateProperties.DRIPSTONE_THICKNESS, DripstoneThickness.FRUSTUM);
    private static final BlockState BS_DRIPSTONE_MIDDLE_DOWN = Blocks.POINTED_DRIPSTONE.defaultBlockState()
            .setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN)
            .setValue(BlockStateProperties.DRIPSTONE_THICKNESS, DripstoneThickness.MIDDLE);
    private static final BlockState BS_DRIPSTONE_BASE_DOWN = Blocks.POINTED_DRIPSTONE.defaultBlockState()
            .setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN)
            .setValue(BlockStateProperties.DRIPSTONE_THICKNESS, DripstoneThickness.BASE);

    private final int    maxHeight;
    private final double maxRadius;
    private final double minRadius;

    private static final double MIN_SATELLITE_RADIUS = 5.5;
    private static final double MAX_SATELLITE_RADIUS = 15.5;
    private final int    gridChunks;
    private final double spawnChance;
    private final int    yVariance;
    private final int    bridgeMaxRange;
    private final double bridgeChance;

    private final IslandPlacer placer;
    private final IslandShape  shape;
    private final AeroNoise    heightVariance;
    private final AeroNoise    bridgeNoise;
    private final AeroNoise    treeNoise;
    private final AeroNoise    stalactiteNoise;
    private final long         seed;

    private final int searchRadius;

    private final IslandCache islandCache = new IslandCache();

    private static final int MAX_BRIDGE_CACHE_SIZE = 2048;
    private final Long2ObjectLinkedOpenHashMap<List<BridgePair>> islandBridgeCache =
            new Long2ObjectLinkedOpenHashMap<>(MAX_BRIDGE_CACHE_SIZE);
    private final StampedLock bridgeLock = new StampedLock();

    private final ChunkIslandCache chunkCache;

    public LowerIslandGenerator(long worldSeed, Layer2Settings cfg, ChunkIslandCache sharedChunkCache) {
        this.seed           = worldSeed;
        this.maxHeight      = cfg.maxHeight();
        this.maxRadius      = cfg.maxRadius();
        this.minRadius      = cfg.minRadius();
        this.gridChunks     = cfg.gridChunks();
        this.spawnChance    = cfg.spawnChance();
        this.yVariance      = cfg.yVariance();
        this.bridgeMaxRange = 80;
        this.bridgeChance   = cfg.bridgeChance();
        this.searchRadius   = Math.max(2, (int) Math.ceil(cfg.maxRadius() / (gridChunks * 16.0)) + 1);
        this.chunkCache     = sharedChunkCache;
        this.placer         = new IslandPlacer(worldSeed ^ 0x2L, gridChunks, spawnChance, true, cfg.maxRadius());
        this.shape          = new IslandShape(worldSeed ^ 0x3L);
        this.heightVariance = new AeroNoise(worldSeed ^ 0x4L);
        this.bridgeNoise    = new AeroNoise(worldSeed ^ 0x5L);
        this.treeNoise      = new AeroNoise(worldSeed ^ 0x6L);
        this.stalactiteNoise = new AeroNoise(worldSeed ^ 0x7L);
    }

    public LowerIslandGenerator(long worldSeed) {
        this(worldSeed, Layer2Settings.DEFAULT, new ChunkIslandCache());
    }


    public IslandData getIslandData(int cx, int cz) {
        return islandCache.get(cx, cz, key -> computeIslandData(cx, cz));
    }

    private IslandData computeIslandData(int cx, int cz) {
        long selfPacked = ChunkKey.of(cx, cz);
        long archipelagoCentre = placer.findArchipelagoCentreFor(cx, cz, searchRadius);
        boolean isSatellite = archipelagoCentre != IslandPlacer.NO_ISLAND;
        boolean isArchipelagoCentre = !isSatellite && placer.isArchipelagoCentre(selfPacked);
        boolean isArchipelagoIsland = isArchipelagoCentre || isSatellite;

        double nOff  = heightVariance.noise2D(cx * 0.0015 + 9999, cz * 0.0015 + 9999);
        int yOffset  = (int) Math.round(nOff * yVariance);

        int layerMid = (LAYER_MIN_Y + LAYER_MAX_Y) / 2;
        int centreY  = layerMid + yOffset;

        double hFrac = 0.4 + (heightVariance.noise2D(cx * 0.007, cz * 0.007) + 1.0) * 0.5 * 0.6;
        int islandH  = (int)(maxHeight * hFrac);

        double v      = (heightVariance.noise2D(cx * 0.004, cz * 0.004) + 1.0) * 0.5;
        double radius = minRadius + v * (maxRadius - minRadius);

        if (isArchipelagoCentre) {
            islandH = (int) Math.round(islandH * IslandPlacer.ARCHIPELAGO_SCALE);
            radius  = radius * IslandPlacer.ARCHIPELAGO_SCALE;
        } else if (isArchipelagoIsland) {
            double sv = (heightVariance.noise2D(cx * 0.02 + 4242, cz * 0.02 + 4242) + 1.0) * 0.5;
            radius  = MIN_SATELLITE_RADIUS + sv * (MAX_SATELLITE_RADIUS - MIN_SATELLITE_RADIUS);
            islandH = (int) Math.round(islandH * IslandPlacer.ARCHIPELAGO_SCALE * IslandPlacer.SATELLITE_SCALE);
        }

        int bottomY  = centreY - islandH / 2;
        int topY     = bottomY + islandH;

        if (bottomY < LAYER_MIN_Y) { bottomY = LAYER_MIN_Y; topY = bottomY + islandH; }
        if (topY    > LAYER_MAX_Y) { topY    = LAYER_MAX_Y; bottomY = topY - islandH; }
        bottomY = Math.max(bottomY, LAYER_MIN_Y);

        int    profile        = IslandShape.computeProfile(cx, cz);
        double noiseIntensity = shape.computeNoiseIntensity(cx, cz);

        return new IslandData(cx, cz, bottomY, topY, radius, profile, noiseIntensity);
    }


    public int[] getIslandYBounds(int cx, int cz) {
        IslandData d = getIslandData(cx, cz);
        return new int[]{d.bottomY, d.topY};
    }

    public double getIslandRadius(int cx, int cz) {
        return getIslandData(cx, cz).radius;
    }


    public void fillChunk(ChunkAccess chunk, int chunkX, int chunkZ) {
        fillChunk(new ChunkAccessWriter(chunk), chunkX, chunkZ);
    }

    public void fillChunk(ChunkWriter chunk, int chunkX, int chunkZ) {
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;

        LongArrayList centres = chunkCache.get(LAYER_ID, chunkX, chunkZ,
                key -> placer.getIslandCentresForChunk(chunkX, chunkZ, searchRadius));

        if (centres.isEmpty()) return;

        IslandData[] islandData = new IslandData[centres.size()];
        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            islandData[i] = getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));
        }

        List<BridgePair> chunkBridges = new ArrayList<>();
        double bridgeMargin = 6.0;
        for (IslandData d : islandData) {
            List<BridgePair> pairs = getBridgesForIsland(d);
            for (BridgePair bp : pairs) {
                int minBx = Math.min(bp.src().cx, bp.other().cx);
                int maxBx = Math.max(bp.src().cx, bp.other().cx);
                int minBz = Math.min(bp.src().cz, bp.other().cz);
                int maxBz = Math.max(bp.src().cz, bp.other().cz);
                if (maxBx + bridgeMargin >= baseX && minBx - bridgeMargin <= baseX + 15
                        && maxBz + bridgeMargin >= baseZ && minBz - bridgeMargin <= baseZ + 15) {
                    chunkBridges.add(bp);
                }
            }
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (IslandData d : islandData) {
            double margin = NOISE_DEFORM + d.radius;
            if (d.cx + margin < baseX || d.cx - margin > baseX + 15 ||
                    d.cz + margin < baseZ || d.cz - margin > baseZ + 15) {
                continue;
            }

            int minLx = Math.max(0, (int) Math.floor(d.cx - margin) - baseX);
            int maxLx = Math.min(15, (int) Math.ceil(d.cx + margin) - baseX);
            int minLz = Math.max(0, (int) Math.floor(d.cz - margin) - baseZ);
            int maxLz = Math.min(15, (int) Math.ceil(d.cz + margin) - baseZ);
            if (minLx > maxLx || minLz > maxLz) continue;

            double maxMarginSq = margin * margin;

            for (int lx = minLx; lx <= maxLx; lx++) {
                int wx = baseX + lx;
                double dx = wx - d.cx;
                double dxSq = dx * dx;
                if (dxSq >= maxMarginSq) continue;

                for (int lz = minLz; lz <= maxLz; lz++) {
                    int wz = baseZ + lz;
                    double dz = wz - d.cz;
                    if (dxSq + dz * dz >= maxMarginSq) continue;

                    IslandShape.XZCache xz = shape.precomputeXZ(
                            wx, wz, d.cx, d.cz, d.radius, NOISE_DEFORM,
                            d.shapeNoiseIntensity, d.shapeProfile);

                    if (!shape.isSolid(d.topY, d.bottomY, d.topY, xz)) {
                        continue;
                    }

                    boolean prevSolid = false;
                    int depthFromSurface = 0;
                    int surfaceY = -1;
                    int bottomSurfaceY = -1;
                    for (int wy = d.topY; wy >= d.bottomY; wy--) {
                        boolean solid = shape.isSolid(wy, d.bottomY, d.topY, xz);
                        if (solid) {
                            BlockState block;
                            if (!prevSolid) {
                                block = BS_GRASS_BLOCK;
                                depthFromSurface = 0;
                                surfaceY = wy;
                            } else {
                                depthFromSurface++;
                                block = depthFromSurface <= 3
                                        ? BS_DIRT
                                        : BS_STONE;
                            }
                            chunk.setBlockState(wx, wy, wz, block);
                            bottomSurfaceY = wy;
                        }
                        prevSolid = solid;
                    }

                    if (isInTreeEdgeBand(xz.distSq, d.radius)) {
                        placeTrunk(chunk, wx, wz, surfaceY, pos);
                    }

                    placeStalactite(chunk, wx, wz, bottomSurfaceY);
                }
            }
        }

        if (!chunkBridges.isEmpty()) {
            for (int lx = 0; lx < 16; lx++) {
                int wx = baseX + lx;
                for (int lz = 0; lz < 16; lz++) {
                    int wz = baseZ + lz;
                    fillBridges(chunk, wx, wz, chunkBridges);
                }
            }
        }

    }

    public void releaseChunkCache(int chunkX, int chunkZ) {
        chunkCache.release(LAYER_ID, chunkX, chunkZ);
    }

    public IslandPlacer getPlacer() { return placer; }

    public int getSearchRadius() { return searchRadius; }

    public LongArrayList getCachedIslandCentresForChunk(int chunkX, int chunkZ) {
        return chunkCache.get(LAYER_ID, chunkX, chunkZ,
                key -> placer.getIslandCentresForChunk(chunkX, chunkZ, searchRadius));
    }

    public IslandShape getShape() { return shape; }

    @Override
    public long worldSeed() { return seed; }


    public void clearVanillaVegetationInCentralZone(WorldGenLevel region, ChunkAccess chunk) {
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        int baseX  = chunkX << 4;
        int baseZ  = chunkZ << 4;

        LongArrayList centres = chunkCache.get(LAYER_ID, chunkX, chunkZ,
                key -> placer.getIslandCentresForChunk(chunkX, chunkZ, searchRadius));
        if (centres.isEmpty()) return;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            IslandData d = getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));

            double centralRadius = TREE_EDGE_BAND_START * d.radius;
            if (d.cx + centralRadius < baseX || d.cx - centralRadius > baseX + 15
                    || d.cz + centralRadius < baseZ || d.cz - centralRadius > baseZ + 15) {
                continue;
            }

            int minLx = Math.max(0, (int) Math.floor(d.cx - centralRadius) - baseX);
            int maxLx = Math.min(15, (int) Math.ceil(d.cx + centralRadius) - baseX);
            int minLz = Math.max(0, (int) Math.floor(d.cz - centralRadius) - baseZ);
            int maxLz = Math.min(15, (int) Math.ceil(d.cz + centralRadius) - baseZ);
            if (minLx > maxLx || minLz > maxLz) continue;

            double centralRadiusSq = centralRadius * centralRadius;

            for (int lx = minLx; lx <= maxLx; lx++) {
                int wx = baseX + lx;
                double dx = wx - d.cx;
                double dxSq = dx * dx;
                if (dxSq >= centralRadiusSq) continue;

                for (int lz = minLz; lz <= maxLz; lz++) {
                    int wz = baseZ + lz;
                    double dz = wz - d.cz;
                    if (dxSq + dz * dz >= centralRadiusSq) continue;

                    IslandShape.XZCache xz = shape.precomputeXZ(
                            wx, wz, d.cx, d.cz, d.radius, NOISE_DEFORM,
                            d.shapeNoiseIntensity, d.shapeProfile);

                    if (isInTreeEdgeBand(xz.distSq, d.radius)) continue;
                    if (!shape.isSolid(d.topY, d.bottomY, d.topY, xz)) continue;

                    for (int wy = d.topY; wy <= d.topY + 16; wy++) {
                        pos.set(wx, wy, wz);
                        BlockState bs = region.getBlockState(pos);
                        if (bs.isAir()) continue;
                        if (bs.is(BlockTags.LOGS) || bs.is(BlockTags.LEAVES)
                                || bs.is(BlockTags.SAPLINGS) || bs.is(BlockTags.FLOWERS)
                                || bs.is(BlockTags.REPLACEABLE_BY_TREES)
                                || bs.is(Blocks.SNOW) || bs.is(Blocks.SNOW_BLOCK)) {
                            region.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
        }
    }


    private static boolean isInTreeEdgeBand(double distSq, double radius) {
        double bandStartSq = (TREE_EDGE_BAND_START * radius) * (TREE_EDGE_BAND_START * radius);
        return distSq >= bandStartSq;
    }

    private int placeTrunk(ChunkWriter chunk, int wx, int wz,
                           int surfaceY, BlockPos.MutableBlockPos pos) {
        if (surfaceY < 0) return -1;
        double tn = treeNoise.noise2D(wx * 0.18, wz * 0.18);
        if (tn < 0.55) return -1;

        double typeSample = treeNoise.noise2D(wx * 0.07 + 500, wz * 0.07 + 500);
        boolean isBirch = typeSample > 0.3;
        int trunkHeight = 4 + (int)((treeNoise.noise2D(wx * 0.31, wz * 0.31) + 1.0) * 0.5 * 3);

        BlockState log = isBirch
                ? BS_BIRCH_LOG
                : BS_OAK_LOG;
        for (int dy = 1; dy <= trunkHeight; dy++) {
            int wy = surfaceY + dy;
            if (chunk.getBlockState(wx, wy, wz).isAir()) chunk.setBlockState(wx, wy, wz, log);
        }
        return surfaceY + trunkHeight;
    }

    @Nullable
    public AeroTreeCover.TreeSpans sampleTreeColumn(int wx, int wz, IslandData d, int surfaceY) {
        if (surfaceY < 0) return null;
        int leafRadius = 2;

        for (int dlx = -leafRadius; dlx <= leafRadius; dlx++) {
            for (int dlz = -leafRadius; dlz <= leafRadius; dlz++) {
                int tx = wx - dlx;
                int tz = wz - dlz;
                double dx = tx - d.cx;
                double dz = tz - d.cz;
                double distSq = dx * dx + dz * dz;
                if (!isInTreeEdgeBand(distSq, d.radius)) continue;

                double tn = treeNoise.noise2D(tx * 0.18, tz * 0.18);
                if (tn < 0.55) continue;

                double typeSample = treeNoise.noise2D(tx * 0.07 + 500, tz * 0.07 + 500);
                boolean isBirch = typeSample > 0.3;
                int trunkHeight = 4 + (int)((treeNoise.noise2D(tx * 0.31, tz * 0.31) + 1.0) * 0.5 * 3);

                BlockState leaves = isBirch ? BS_BIRCH_LEAVES : BS_OAK_LEAVES;
                BlockState log = isBirch ? BS_BIRCH_LOG : BS_OAK_LOG;

                if (Math.abs(dlx) == leafRadius && Math.abs(dlz) == leafRadius) continue;

                int topLog = surfaceY + trunkHeight;
                int cBottom = topLog - 1;
                int cTop = topLog + leafRadius;

                int trunkBottom = -1, trunkTop = -1;
                if (dlx == 0 && dlz == 0) {
                    trunkBottom = surfaceY + 1;
                    trunkTop = cBottom - 1;
                }

                return new AeroTreeCover.TreeSpans(
                        trunkBottom, trunkTop, log,
                        cBottom, cTop, leaves
                );
            }
        }
        return null;
    }

    private void placeStalactite(ChunkWriter chunk, int wx, int wz, int bottomSurfaceY) {
        if (bottomSurfaceY < 0) return;

        double sn = stalactiteNoise.noise2D(wx * 0.22 + 1000, wz * 0.22 + 1000);
        if (sn < STALACTITE_THRESHOLD) return;

        double lenSample = stalactiteNoise.noise2D(wx * 0.37 + 2000, wz * 0.37 + 2000);
        int length = 1 + (int)((lenSample + 1.0) * 0.5 * 3);
        if (length > 3) length = 3;

        chunk.setBlockState(wx, bottomSurfaceY, wz, BS_DRIPSTONE_BLOCK);

        for (int dy = 1; dy <= length; dy++) {
            int wy = bottomSurfaceY - dy;
            if (wy < LAYER_MIN_Y) break;
            if (!chunk.getBlockState(wx, wy, wz).isAir()) break;

            BlockState segment;
            if (dy == length) {
                segment = BS_DRIPSTONE_TIP_DOWN;
            } else if (length == 1) {
                segment = BS_DRIPSTONE_TIP_DOWN;
            } else if (dy == 1) {
                segment = BS_DRIPSTONE_BASE_DOWN;
            } else if (dy == length - 1) {
                segment = BS_DRIPSTONE_FRUSTUM_DOWN;
            } else {
                segment = BS_DRIPSTONE_MIDDLE_DOWN;
            }
            chunk.setBlockState(wx, wy, wz, segment);
        }
    }

    public void placeTreesInRegion(WorldGenLevel region, ChunkAccess chunk) {
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        int baseX  = chunkX << 4;
        int baseZ  = chunkZ << 4;

        LongArrayList centres = chunkCache.get(LAYER_ID, chunkX, chunkZ,
                key -> placer.getIslandCentresForChunk(chunkX, chunkZ, searchRadius));
        if (centres.isEmpty()) return;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            IslandData d = getIslandData(ChunkKey.x(packed), ChunkKey.z(packed));

            double margin = NOISE_DEFORM + d.radius + 2.0;
            if (d.cx + margin < baseX || d.cx - margin > baseX + 15
                    || d.cz + margin < baseZ || d.cz - margin > baseZ + 15) {
                continue;
            }

            int minLx = Math.max(0, (int) Math.floor(d.cx - margin) - baseX);
            int maxLx = Math.min(15, (int) Math.ceil(d.cx + margin) - baseX);
            int minLz = Math.max(0, (int) Math.floor(d.cz - margin) - baseZ);
            int maxLz = Math.min(15, (int) Math.ceil(d.cz + margin) - baseZ);
            if (minLx > maxLx || minLz > maxLz) continue;

            double maxMarginSq = margin * margin;

            for (int lx = minLx; lx <= maxLx; lx++) {
                int wx = baseX + lx;
                double dx = wx - d.cx;
                double dxSq = dx * dx;
                if (dxSq >= maxMarginSq) continue;

                for (int lz = minLz; lz <= maxLz; lz++) {
                    int wz = baseZ + lz;
                    double dz = wz - d.cz;
                    double distSq = dxSq + dz * dz;
                    if (distSq >= maxMarginSq) continue;

                    if (!isInTreeEdgeBand(distSq, d.radius)) continue;

                    double tn = treeNoise.noise2D(wx * 0.18, wz * 0.18);
                    if (tn < 0.55) continue;

                    IslandShape.XZCache xz = shape.precomputeXZ(
                            wx, wz, d.cx, d.cz, d.radius, NOISE_DEFORM,
                            d.shapeNoiseIntensity, d.shapeProfile);
                    if (!shape.isSolid(d.topY, d.bottomY, d.topY, xz)) continue;

                    int surfaceY = -1;
                    for (int wy = d.topY; wy >= d.bottomY; wy--) {
                        if (shape.isSolid(wy, d.bottomY, d.topY, xz)
                                && !shape.isSolid(wy + 1, d.bottomY, d.topY, xz)) {
                            surfaceY = wy;
                            break;
                        }
                    }
                    if (surfaceY < 0) continue;

                    double typeSample = treeNoise.noise2D(wx * 0.07 + 500, wz * 0.07 + 500);
                    boolean isBirch = typeSample > 0.3;
                    int trunkHeight = 4 + (int)((treeNoise.noise2D(wx * 0.31, wz * 0.31) + 1.0) * 0.5 * 3);

                    BlockState leaves = isBirch
                            ? BS_BIRCH_LEAVES
                            : BS_OAK_LEAVES;
                    int topLog = surfaceY + trunkHeight;
                    int leafRadius = 2;
                    for (int dlx = -leafRadius; dlx <= leafRadius; dlx++) {
                        for (int dlz = -leafRadius; dlz <= leafRadius; dlz++) {
                            for (int dly = -1; dly <= leafRadius; dly++) {
                                if (Math.abs(dlx) == leafRadius && Math.abs(dlz) == leafRadius) continue;
                                pos.set(wx + dlx, topLog + dly, wz + dlz);
                                if (region.getBlockState(pos).isAir()) {
                                    region.setBlock(pos, leaves, 2);
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    private List<BridgePair> getBridgesForIsland(IslandData src) {
        long key = ChunkKey.of(src.cx, src.cz);

        long stamp = bridgeLock.readLock();
        try {
            List<BridgePair> existing = islandBridgeCache.get(key);
            if (existing != null) return existing;
        } finally {
            bridgeLock.unlockRead(stamp);
        }

        List<BridgePair> pairs = new ArrayList<>();
        int cellX = Math.floorDiv(src.cx, gridChunks * 16);
        int cellZ = Math.floorDiv(src.cz, gridChunks * 16);

        long srcArchCentre = placer.isArchipelagoCentre(key)
                ? key
                : placer.findArchipelagoCentreFor(src.cx, src.cz, searchRadius);
        if (srcArchCentre != IslandPlacer.NO_ISLAND && !placer.isArchipelagoCentre(key)) {
            IslandData centreData = getIslandData(ChunkKey.x(srcArchCentre), ChunkKey.z(srcArchCentre));
            pairs.add(new BridgePair(src, centreData, Math.min(src.topY, centreData.topY) - 1, true));
        }

        for (int dcx = -searchRadius; dcx <= searchRadius; dcx++) {
            for (int dcz = -searchRadius; dcz <= searchRadius; dcz++) {
                long centre = placer.getCentreForCell(cellX + dcx, cellZ + dcz);
                if (centre == IslandPlacer.NO_ISLAND) continue;

                addCandidateBridge(src, centre, pairs);

                if (placer.isArchipelagoCentre(centre)) {
                    for (long sat : placer.getSatellitesForCentre(centre)) {
                        addCandidateBridge(src, sat, pairs);
                    }
                }
            }
        }
        List<BridgePair> result = pairs.isEmpty() ? List.of() : pairs;

        stamp = bridgeLock.writeLock();
        try {
            List<BridgePair> existing = islandBridgeCache.get(key);
            if (existing != null) return existing;

            islandBridgeCache.putAndMoveToLast(key, result);
            while (islandBridgeCache.size() > MAX_BRIDGE_CACHE_SIZE) {
                islandBridgeCache.removeFirst();
            }
            return result;
        } finally {
            bridgeLock.unlockWrite(stamp);
        }
    }

    private void addCandidateBridge(IslandData src, long otherPacked, List<BridgePair> pairs) {
        int ocx = ChunkKey.x(otherPacked);
        int ocz = ChunkKey.z(otherPacked);
        if (ocx == src.cx && ocz == src.cz) return;

        for (BridgePair bp : pairs) {
            if (bp.other().cx == ocx && bp.other().cz == ocz) return;
        }

        double distSq = (double)(src.cx - ocx) * (src.cx - ocx) + (double)(src.cz - ocz) * (src.cz - ocz);
        if (distSq > (double) bridgeMaxRange * bridgeMaxRange) return;

        long bridgeHash = hash(src.cx, src.cz, ocx, ocz);
        double roll = ((bridgeHash >>> 1) & 0xFFFFFFL) / (double) 0xFFFFFFL;
        if (roll > bridgeChance) return;

        IslandData other = getIslandData(ocx, ocz);
        boolean amethyst = placer.isSameArchipelago(src.cx, src.cz, ocx, ocz)
                || placer.isSameArchipelago(ocx, ocz, src.cx, src.cz);
        pairs.add(new BridgePair(src, other, Math.min(src.topY, other.topY) - 1, amethyst));
    }

    @FunctionalInterface
    public interface BridgeBlockSink {
        void accept(int wy, BlockState block);
    }

    private void fillBridges(ChunkWriter chunk, int wx, int wz, List<BridgePair> pairs) {
        forEachBridgeBlock(wx, wz, pairs, (wy, block) -> {
            if (chunk.getBlockState(wx, wy, wz).isAir()) chunk.setBlockState(wx, wy, wz, block);
        });
    }

    public void collectBridgeBlocks(int wx, int wz, LongArrayList centres, BridgeBlockSink sink) {
        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            List<BridgePair> pairs = getBridgesForIsland(getIslandData(ChunkKey.x(packed), ChunkKey.z(packed)));
            if (!pairs.isEmpty()) forEachBridgeBlock(wx, wz, pairs, sink);
        }
    }

    private void forEachBridgeBlock(int wx, int wz, List<BridgePair> pairs, BridgeBlockSink sink) {
        for (BridgePair bp : pairs) {

            double t = projectPointOntoSegment(wx, wz, bp.src().cx, bp.src().cz, bp.other().cx, bp.other().cz);
            if (t < 0.05 || t > 0.95) continue;

            double lineX = bp.src().cx + t * (bp.other().cx - bp.src().cx);
            double lineZ = bp.src().cz + t * (bp.other().cz - bp.src().cz);
            double perpDistSq = (wx - lineX) * (wx - lineX) + (wz - lineZ) * (wz - lineZ);

            double along = bridgeNoise.noise2D(t * 40.0 + 500.0, bp.bridgeSalt());

            double bridgeWidth = 2.5
                    + bridgeNoise.noise2D(wx * 0.1, wz * 0.1) * 1.0
                    + along * 1.2;
            if (perpDistSq > bridgeWidth * bridgeWidth) continue;

            double sag = Math.sin(t * Math.PI) * 1.3;
            double wobble = bridgeNoise.noise2D(t * 25.0 + 1000.0, bp.bridgeSalt() * 1.7) * 1.4;
            int yOffset = (int) Math.round(sag + wobble);
            int baseY = bp.bridgeY() - yOffset;

            double thicknessRoll = bridgeNoise.noise2D(wx * 0.07 + 300.0, wz * 0.07 + 300.0);
            int extraLayer = thicknessRoll > 0.15 ? 1 : 0;

            for (int dy = -1; dy <= 1 + extraLayer; dy++) {
                int wy = baseY + dy;
                BlockState bridgeBlock;
                boolean isEdge = perpDistSq > (bridgeWidth - 0.8) * (bridgeWidth - 0.8);
                if (bp.amethyst()) {
                    boolean placeCluster = dy >= 1 || (isEdge && thicknessRoll > 0.4);
                    bridgeBlock = placeCluster ? BS_AMETHYST_CLUSTER : BS_AMETHYST_BLOCK;
                } else {
                    bridgeBlock = (dy <= 0) ? BS_OAK_LOG : BS_MANGROVE;
                }
                sink.accept(wy, bridgeBlock);
            }
        }
    }


    private double projectPointOntoSegment(int px, int pz, int ax, int az, int bx, int bz) {
        double dx = bx - ax, dz = bz - az;
        double len2 = dx * dx + dz * dz;
        if (len2 == 0) return 0;
        return ((px - ax) * dx + (pz - az) * dz) / len2;
    }

    private long hash(int ax, int az, int bx, int bz) {
        long h = seed
                ^ ((long)(ax + bx) * 341873128712L)
                ^ ((long)(az + bz) * 132897987541L)
                ^ ((long)(ax * bz) * 998244353L);
        h = h ^ (h >>> 30);
        h *= 0xBF58476D1CE4E5B9L;
        return h ^ (h >>> 31);
    }

    private record BridgePair(IslandData src, IslandData other, int bridgeY, boolean amethyst) {
        double bridgeSalt() {
            long h = ((long) src.cx * 341873128712L) ^ ((long) src.cz * 132897987541L)
                    ^ ((long) other.cx * 2654435761L) ^ ((long) other.cz * 998244353L);
            h = h ^ (h >>> 33);
            h *= 0xFF51AFD7ED558CCDL;
            h = h ^ (h >>> 33);
            return (h & 0xFFFFFL) / (double) 0xFFFFFL * 1000.0;
        }
    }
    public int getDeformedTopY(int wx, int wz, IslandData d) {
        IslandShape.XZCache xz = shape.precomputeXZ(
                wx, wz, d.cx, d.cz, d.radius, NOISE_DEFORM,
                d.shapeNoiseIntensity, d.shapeProfile);

        if (!shape.isSolid(d.topY, d.bottomY, d.topY, xz)) return d.bottomY - 1;

        int lo = d.bottomY, hi = d.topY;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (shape.isSolid(mid, d.bottomY, d.topY, xz)) lo = mid;
            else hi = mid - 1;
        }
        if (shape.isSolid(lo + 1, d.bottomY, d.topY, xz)) return d.bottomY - 1;
        return lo;
    }

    public int getDeformedBottomY(int wx, int wz, IslandData d) {
        IslandShape.XZCache xz = shape.precomputeXZ(
                wx, wz, d.cx, d.cz, d.radius, NOISE_DEFORM,
                d.shapeNoiseIntensity, d.shapeProfile);

        if (!shape.isSolid(d.topY, d.bottomY, d.topY, xz)) return d.topY + 1;

        int lo = d.bottomY, hi = d.topY;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (shape.isSolid(mid, d.bottomY, d.topY, xz)) hi = mid;
            else lo = mid + 1;
        }
        return lo;
    }

}