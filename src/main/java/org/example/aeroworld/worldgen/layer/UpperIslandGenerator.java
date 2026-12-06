package org.example.aeroworld.worldgen.layer;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.example.aeroworld.worldgen.cache.ChunkIslandCache;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.cache.IslandCache;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.noise.AeroNoise;
import org.example.aeroworld.worldgen.noise.IslandPlacer;
import org.example.aeroworld.worldgen.util.ChunkWriter;
import org.example.aeroworld.worldgen.util.ChunkAccessWriter;
import org.example.aeroworld.config.Layer4Settings;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class UpperIslandGenerator {

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final int LAYER_MIN_Y = 1900;
    public static final int LAYER_MAX_Y = 2031;

    public static final int LAYER_ID = 2;

    private final int    minHeight;
    private final int    maxHeight;
    private final double minRadius;
    private final double maxRadius;
    private final int    tentacleCount;
    private final int    tentacleMinLen;
    private final int    tentacleMaxLen;
    private final double tentacleBend;

    private static final double CAP_NOISE_DEF  = 8.0;
    private static final double TENTACLE_BASE_R = 5.0;
    private static final double TENTACLE_TIP_R  = 1.5;

    private static final double GOLDEN_ANGLE = 2.0 * Math.PI * (1.0 - (Math.sqrt(5.0) - 1.0) / 2.0);


    private static final int SPIRAL_STRAIGHT = 0;
    private static final int SPIRAL_IN       = 1;
    private static final int SPIRAL_OUT      = 2;


    private static final int MAX_HOLE_WARNINGS = 200;
    private static final net.minecraft.world.level.block.state.BlockState BS_STONE =
            Blocks.STONE.defaultBlockState();
    private static final AtomicLong holeWarnCount = new AtomicLong(0);

    private final IslandPlacer placer;
    private final AeroNoise    heightVariance;
    private final AeroNoise    capEdgeNoise;
    private final AeroNoise    tentacleNoise;

    private final int searchRadius;

    private final IslandCache islandCache = new IslandCache();
    private final ChunkIslandCache chunkCache;

    public UpperIslandGenerator(long worldSeed, Layer4Settings cfg, ChunkIslandCache sharedChunkCache) {
        this.minHeight      = cfg.minHeight();
        this.maxHeight      = cfg.maxHeight();
        this.minRadius      = cfg.minRadius();
        this.maxRadius      = cfg.maxRadius();
        this.tentacleCount  = cfg.tentacleCount();
        this.tentacleMinLen = cfg.tentacleMinLen();
        this.tentacleMaxLen = cfg.tentacleMaxLen();
        this.tentacleBend   = cfg.tentacleBend();
        this.searchRadius   = Math.max(2, (int) Math.ceil(cfg.maxRadius() / (cfg.gridChunks() * 16.0)) + 1);
        this.chunkCache     = sharedChunkCache;
        this.placer         = new IslandPlacer(worldSeed ^ 0x20L, cfg.gridChunks(), cfg.spawnChance(), false, cfg.maxRadius());
        this.heightVariance = new AeroNoise(worldSeed ^ 0x22L);
        this.capEdgeNoise   = new AeroNoise(worldSeed ^ 0x23L);
        this.tentacleNoise  = new AeroNoise(worldSeed ^ 0x24L);
    }

    public UpperIslandGenerator(long worldSeed) {
        this(worldSeed, Layer4Settings.DEFAULT, new ChunkIslandCache());
    }


    public IslandData getIslandData(int cx, int cz) {
        return islandCache.get(cx, cz, key -> computeIslandData(cx, cz));
    }

    private IslandData computeIslandData(int cx, int cz) {
        double v      = (heightVariance.noise2D(cx * 0.004, cz * 0.004) + 1.0) * 0.5;
        int bandRange = LAYER_MAX_Y - LAYER_MIN_Y - maxHeight;
        int botY      = LAYER_MIN_Y + (int)(v * bandRange);
        int islandH   = minHeight + (int)((heightVariance.noise2D(cx * 0.009, cz * 0.009) + 1.0)
                * 0.5 * (maxHeight - minHeight));
        int topY      = Math.min(botY + islandH, LAYER_MAX_Y);

        double vr     = (heightVariance.noise2D(cx * 0.015, cz * 0.015) + 1.0) * 0.5;
        double radius = minRadius + vr * (maxRadius - minRadius);

        int capBaseY        = botY + (topY - botY) / 3;
        double[][] tentacles = buildTentacles(cx, cz, capBaseY);

        return new IslandData(cx, cz, botY, topY, radius, tentacles);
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

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (IslandData d : islandData) {
            if (d.radius < minRadius) continue;
            if (d.height() < minHeight) continue;

            double margin = Math.max(d.radius, tentacleBend * 2.0) + CAP_NOISE_DEF;
            if (d.cx + margin < baseX || d.cx - margin > baseX + 15) continue;
            if (d.cz + margin < baseZ || d.cz - margin > baseZ + 15) continue;

            int capBaseY     = d.bottomY + d.height() / 3;
            int tentacleFloor = Math.max(LAYER_MIN_Y - tentacleMaxLen, -64);

            double capMargin = d.radius + CAP_NOISE_DEF;
            int minLx = Math.max(0, (int) Math.floor(d.cx - capMargin) - baseX);
            int maxLx = Math.min(15, (int) Math.ceil(d.cx + capMargin) - baseX);
            int minLz = Math.max(0, (int) Math.floor(d.cz - capMargin) - baseZ);
            int maxLz = Math.min(15, (int) Math.ceil(d.cz + capMargin) - baseZ);

            if (minLx <= maxLx && minLz <= maxLz) {
                double capMaxDistSq = d.radius * d.radius * 1.5625;
                for (int lx = minLx; lx <= maxLx; lx++) {
                    int wx = baseX + lx;
                    for (int lz = minLz; lz <= maxLz; lz++) {
                        int wz = baseZ + lz;

                        CapXZCache capXZ = precomputeCapXZ(wx, wz);
                        double capDx = (wx - d.cx) + capXZ.nx;
                        double capDz = (wz - d.cz) + capXZ.nz;
                        double colDistSq = capDx * capDx + capDz * capDz;
                        if (colDistSq <= capMaxDistSq) {
                            for (int wy = capBaseY; wy <= d.topY; wy++) {
                                if (!isCapSolid(wy, capBaseY, d.topY, d.radius, colDistSq)) continue;
                                chunk.setBlockState(wx, wy, wz, BS_STONE);
                            }
                        }
                    }
                }
            }

            fillTentaclesDirect(chunk, baseX, baseZ, capBaseY, tentacleFloor, d.tentacleData);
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

    private static final class CapXZCache {
        final double nx, nz;
        CapXZCache(double nx, double nz) { this.nx = nx; this.nz = nz; }
    }

    private CapXZCache precomputeCapXZ(int wx, int wz) {
        double nx = capEdgeNoise.fbm2D(wx * 0.04, wz * 0.04, 2, 2.0, 0.5) * CAP_NOISE_DEF;
        double nz = capEdgeNoise.fbm2D(wx * 0.04 + 99, wz * 0.04 + 99, 2, 2.0, 0.5) * CAP_NOISE_DEF;
        return new CapXZCache(nx, nz);
    }

    private boolean isCapSolid(int wy, int capBaseY, int topY, double radius, double colDistSq) {
        if (wy < capBaseY || wy > topY) return false;

        double t      = (double)(wy - capBaseY) / Math.max(1, topY - capBaseY);
        double base   = Math.max(0, 1.0 - t * t);
        double bulge  = t < 0.25 ? (1.0 + (0.25 - t) * 0.6) : 1.0;
        double capRSq = radius * radius * base * bulge * bulge;

        return colDistSq <= capRSq;
    }



    private static final class TentacleXZCache {
        final double unitNx, unitNz;
        TentacleXZCache(double unitNx, double unitNz) { this.unitNx = unitNx; this.unitNz = unitNz; }
    }

    private TentacleXZCache precomputeTentacleXZ(int wx, int wz) {
        double unitNx = tentacleNoise.fbm2D(wx * 0.08, wz * 0.08, 2, 2.0, 0.5);
        double unitNz = tentacleNoise.fbm2D(wx * 0.08 + 33, wz * 0.08 + 33, 2, 2.0, 0.5);
        return new TentacleXZCache(unitNx, unitNz);
    }


    private double[][] buildTentacles(int cx, int cz, int capBaseY) {
        long typeHash = (long) cx * 374761393L ^ (long) cz * 668265263L;
        typeHash ^= (typeHash >>> 13);
        typeHash *= 0x9E3779B97F4A7C15L;
        int spiralType = (int) Math.abs(typeHash % 3);

        double[][] result = new double[tentacleCount][];
        for (int i = 0; i < tentacleCount; i++) {
            double angleBase = tentacleNoise.noise2D(cx * 0.01 + i * 37, cz * 0.01 + i * 53);
            double angle     = (i * (2.0 * Math.PI / tentacleCount)) + angleBase * 0.5;

            double rootOffset = tentacleNoise.noise2D(cx * 0.02 + i, cz * 0.02 + i + 100);
            double rootR      = 8.0 + rootOffset * 5.0;

            double rootX = cx + Math.cos(angle) * rootR;
            double rootZ = cz + Math.sin(angle) * rootR;

            double bendAngle = angle + tentacleNoise.noise2D(
                    cx * 0.03 + i * 17, cz * 0.03 + i * 23) * 0.8;
            double dirX = Math.cos(bendAngle);
            double dirZ = Math.sin(bendAngle);

            double lenFrac = (tentacleNoise.noise2D(cx * 0.05 + i * 7, cz * 0.05 + i * 11) + 1.0) * 0.5;
            double length  = tentacleMinLen + lenFrac * (tentacleMaxLen - tentacleMinLen);


            double spiralStrength = 0.6 + (tentacleNoise.noise2D(
                    cx * 0.07 + i * 41, cz * 0.07 + i * 59) + 1.0) * 0.4;

            result[i] = new double[]{
                    rootX, rootZ,
                    dirX,  dirZ,
                    length,
                    TENTACLE_BASE_R,
                    spiralType,
                    spiralStrength
            };
        }
        return result;
    }

    private void tentacleCircle(double[] t, double s, double[] out) {
        double rootX = t[0], rootZ = t[1];
        double dirX = t[2], dirZ = t[3];
        double baseR = t[5];
        int spiralType = (int) t[6];
        double spiralStrength = t[7];

        double centerX = rootX + dirX * tentacleBend * s;
        double centerZ = rootZ + dirZ * tentacleBend * s;

        if (spiralType != SPIRAL_STRAIGHT) {
            double spiralAngle = GOLDEN_ANGLE * s * spiralStrength * 4.0;
            if (spiralType == SPIRAL_IN) spiralAngle = -spiralAngle;
            double perpX = -dirZ;
            double perpZ =  dirX;
            centerX += perpX * Math.sin(spiralAngle) * tentacleBend * s;
            centerZ += perpZ * Math.sin(spiralAngle) * tentacleBend * s;
        }

        out[0] = centerX;
        out[1] = centerZ;
        out[2] = baseR + (TENTACLE_TIP_R - baseR) * s;
    }

    public List<int[]> getTentacleYRanges(int wx, int wz, IslandData d) {
        int capBaseY = d.bottomY + d.height() / 3;
        int floorY = Math.max(LAYER_MIN_Y - tentacleMaxLen, -64);
        double[] circle = new double[3];
        List<int[]> result = null;

        for (double[] t : d.tentacleData) {
            double reach = tentacleBend * 2.0 + t[5] + 1.0;
            if (Math.abs(wx - t[0]) > reach || Math.abs(wz - t[1]) > reach) continue;

            double length = t[4];
            int endY = Math.max(floorY, (int) Math.floor(capBaseY - length));
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int wy = capBaseY - 1; wy >= endY; wy--) {
                double s = (capBaseY - wy) / length;
                if (s < 0 || s > 1.0) continue;
                tentacleCircle(t, s, circle);
                double dx = wx - circle[0], dz = wz - circle[1];
                if (dx * dx + dz * dz <= circle[2] * circle[2]) {
                    lo = Math.min(lo, wy);
                    hi = Math.max(hi, wy);
                }
            }
            if (lo <= hi) {
                if (result == null) result = new ArrayList<>(2);
                result.add(new int[]{lo, hi});
            }
        }
        return result;
    }

    private void fillTentaclesDirect(ChunkWriter chunk, int baseX, int baseZ,
                                     int capBaseY, int botY, double[][] tentacles) {
        int chunkMaxX = baseX + 15;
        int chunkMaxZ = baseZ + 15;
        double[] circle = new double[3];

        for (double[] t : tentacles) {
            double length = t[4];

            int startY = capBaseY - 1;
            int endY   = Math.max(botY, (int) Math.floor(capBaseY - length));

            for (int wy = startY; wy >= endY; wy--) {
                double s = (capBaseY - wy) / length;
                if (s < 0 || s > 1.0) continue;

                tentacleCircle(t, s, circle);
                double centerX = circle[0];
                double centerZ = circle[1];
                double tentR = circle[2];
                double tentRSq = tentR * tentR;

                int minBx = (int) Math.floor(centerX - tentR);
                int maxBx = (int) Math.ceil(centerX + tentR);
                int minBz = (int) Math.floor(centerZ - tentR);
                int maxBz = (int) Math.ceil(centerZ + tentR);

                if (maxBx < baseX || minBx > chunkMaxX || maxBz < baseZ || minBz > chunkMaxZ) {
                    continue;
                }

                int fromX = Math.max(baseX, minBx);
                int toX   = Math.min(chunkMaxX, maxBx);
                int fromZ = Math.max(baseZ, minBz);
                int toZ   = Math.min(chunkMaxZ, maxBz);

                for (int bx = fromX; bx <= toX; bx++) {
                    double dx = bx - centerX;
                    double dxSq = dx * dx;
                    for (int bz = fromZ; bz <= toZ; bz++) {
                        double dz = bz - centerZ;
                        if (dxSq + dz * dz <= tentRSq) {
                            chunk.setBlockState(bx, wy, bz, BS_STONE);
                        }
                    }
                }
            }
        }
    }

    private static void logHole(int chunkX, int chunkZ,
                                int wx, int wy, int wz,
                                int cx, int cz, String reason) {
        if (holeWarnCount.incrementAndGet() > MAX_HOLE_WARNINGS) return;
    }

    public int getCapTopY(int wx, int wz, IslandData d) {
        int capBaseY = d.bottomY + d.height() / 3;
        CapXZCache capXZ = precomputeCapXZ(wx, wz);
        double capDx = (wx - d.cx) + capXZ.nx;
        double capDz = (wz - d.cz) + capXZ.nz;
        double colDistSq = capDx * capDx + capDz * capDz;

        if (!isCapSolid(capBaseY, capBaseY, d.topY, d.radius, colDistSq)) {
            return d.bottomY - 1;
        }

        int lo = capBaseY, hi = d.topY;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (isCapSolid(mid, capBaseY, d.topY, d.radius, colDistSq)) lo = mid;
            else hi = mid - 1;
        }
        return lo;
    }

    public int getCapBottomY(int wx, int wz, IslandData d) {
        int capBaseY = d.bottomY + d.height() / 3;
        CapXZCache capXZ = precomputeCapXZ(wx, wz);
        double capDx = (wx - d.cx) + capXZ.nx;
        double capDz = (wz - d.cz) + capXZ.nz;
        double colDistSq = capDx * capDx + capDz * capDz;

        if (!isCapSolid(capBaseY, capBaseY, d.topY, d.radius, colDistSq)) {
            return d.topY + 1;
        }

        return capBaseY;
    }


}