package org.example.aeroworld.worldgen.noise;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.example.aeroworld.worldgen.cache.ChunkKey;

public class IslandPlacer {

    public static final long NO_ISLAND = Long.MIN_VALUE;

    public static final double ARCHIPELAGO_CHANCE = 0.25;

    public static final int SATELLITE_MIN = 5;
    public static final int SATELLITE_MAX = 6;

    public static final double ARCHIPELAGO_SCALE = 0.5;

    public static final double SATELLITE_SCALE = 0.3;

    private static final double SATELLITE_DIST_MIN = 40.0;
    private static final double SATELLITE_DIST_MAX = 70.0;
    public static final double MAX_SATELLITE_RADIUS = 15.5;

    private final long worldSeed;
    private final int  gridSizeChunks;
    private final double spawnChance;
    private final boolean archipelagosEnabled;
    private final double maxRadiusEstimate;

    private static final double MIN_ISLAND_GAP = 24.0;

    public IslandPlacer(long worldSeed, int gridSizeChunks, double spawnChance) {
        this(worldSeed, gridSizeChunks, spawnChance, false, 0.0);
    }

    public IslandPlacer(long worldSeed, int gridSizeChunks, double spawnChance, boolean archipelagosEnabled) {
        this(worldSeed, gridSizeChunks, spawnChance, archipelagosEnabled, 0.0);
    }

    public IslandPlacer(long worldSeed, int gridSizeChunks, double spawnChance, boolean archipelagosEnabled,
                        double maxRadiusEstimate) {
        this.worldSeed           = worldSeed;
        this.gridSizeChunks      = gridSizeChunks;
        this.spawnChance         = spawnChance;
        this.archipelagosEnabled = archipelagosEnabled;
        this.maxRadiusEstimate   = maxRadiusEstimate;
        this.defaultMaxInfluence = maxRadiusEstimate > 0.0
                ? (archipelagosEnabled ? maxRadiusEstimate + 98.0 : maxRadiusEstimate * 2.0 + 34.0)
                : Double.MAX_VALUE;
    }

    private final double defaultMaxInfluence;


    public LongArrayList getIslandCentresForChunk(int chunkX, int chunkZ, int searchRadius) {
        return getIslandCentresForChunk(chunkX, chunkZ, searchRadius, defaultMaxInfluence);
    }

    public LongArrayList getIslandCentresForChunk(int chunkX, int chunkZ, int searchRadius, double maxInfluence) {
        LongArrayList result = new LongArrayList();

        int cellX = Math.floorDiv(chunkX, gridSizeChunks);
        int cellZ = Math.floorDiv(chunkZ, gridSizeChunks);

        if (maxInfluence >= Double.MAX_VALUE - 1.0) {
            for (int dcx = -searchRadius; dcx <= searchRadius; dcx++) {
                for (int dcz = -searchRadius; dcz <= searchRadius; dcz++) {
                    long centre = getCentreForCell(cellX + dcx, cellZ + dcz);
                    if (centre == NO_ISLAND) continue;
                    result.add(centre);

                    if (isArchipelagoCentre(centre)) {
                        long[] satellites = getSatellitesForCentre(centre);
                        for (long sat : satellites) result.add(sat);
                    }
                }
            }
            return result;
        }

        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;

        double effectiveInfluence = archipelagosEnabled ? maxInfluence + SATELLITE_DIST_MAX : maxInfluence;
        int cellSizeBlocks = gridSizeChunks * 16;

        int minCellX = Math.floorDiv((int) Math.floor(baseX - effectiveInfluence), cellSizeBlocks);
        int maxCellX = Math.floorDiv((int) Math.ceil(baseX + 15 + effectiveInfluence), cellSizeBlocks);
        int minCellZ = Math.floorDiv((int) Math.floor(baseZ - effectiveInfluence), cellSizeBlocks);
        int maxCellZ = Math.floorDiv((int) Math.ceil(baseZ + 15 + effectiveInfluence), cellSizeBlocks);

        int startCellX = Math.max(cellX - searchRadius, minCellX);
        int endCellX   = Math.min(cellX + searchRadius, maxCellX);
        int startCellZ = Math.max(cellZ - searchRadius, minCellZ);
        int endCellZ   = Math.min(cellZ + searchRadius, maxCellZ);

        int minBoundX = (int) Math.floor(baseX - maxInfluence);
        int maxBoundX = (int) Math.ceil(baseX + 15 + maxInfluence);
        int minBoundZ = (int) Math.floor(baseZ - maxInfluence);
        int maxBoundZ = (int) Math.ceil(baseZ + 15 + maxInfluence);

        double satMargin = MAX_SATELLITE_RADIUS + 18.0 + 80.0;
        int satMinBoundX = (int) Math.floor(baseX - satMargin);
        int satMaxBoundX = (int) Math.ceil(baseX + 15 + satMargin);
        int satMinBoundZ = (int) Math.floor(baseZ - satMargin);
        int satMaxBoundZ = (int) Math.ceil(baseZ + 15 + satMargin);

        for (int cxIdx = startCellX; cxIdx <= endCellX; cxIdx++) {
            for (int czIdx = startCellZ; czIdx <= endCellZ; czIdx++) {
                long centre = getCentreForCell(cxIdx, czIdx);
                if (centre == NO_ISLAND) continue;

                int cx = ChunkKey.x(centre);
                int cz = ChunkKey.z(centre);

                if (isArchipelagoCentre(centre)) {
                    if (cx >= minBoundX && cx <= maxBoundX && cz >= minBoundZ && cz <= maxBoundZ) {
                        result.add(centre);
                    }
                    long[] satellites = getSatellitesForCentre(centre);
                    for (long sat : satellites) {
                        int sx = ChunkKey.x(sat);
                        int sz = ChunkKey.z(sat);
                        if (sx >= satMinBoundX && sx <= satMaxBoundX && sz >= satMinBoundZ && sz <= satMaxBoundZ) {
                            result.add(sat);
                        }
                    }
                } else {
                    if (cx >= minBoundX && cx <= maxBoundX && cz >= minBoundZ && cz <= maxBoundZ) {
                        result.add(centre);
                    }
                }
            }
        }
        return result;
    }

    public long getCentreForCell(int cellX, int cellZ) {
        long raw = rawCentreForCell(cellX, cellZ);
        if (raw == NO_ISLAND) return NO_ISLAND;
        if (maxRadiusEstimate <= 0.0) return raw;

        int rawX = ChunkKey.x(raw);
        int rawZ = ChunkKey.z(raw);

        double minCentreDist = maxRadiusEstimate * 2.0 + MIN_ISLAND_GAP;

        double pushX = 0.0, pushZ = 0.0;
        boolean anyNeighbour = false;

        for (int dcx = -1; dcx <= 1; dcx++) {
            for (int dcz = -1; dcz <= 1; dcz++) {
                if (dcx == 0 && dcz == 0) continue;
                long neighbourRaw = rawCentreForCell(cellX + dcx, cellZ + dcz);
                if (neighbourRaw == NO_ISLAND) continue;

                int nx = ChunkKey.x(neighbourRaw);
                int nz = ChunkKey.z(neighbourRaw);

                double neighbourEffectiveRadius = maxRadiusEstimate;
                if (archipelagosEnabled && isArchipelagoCentre(neighbourRaw)) {
                    neighbourEffectiveRadius = SATELLITE_DIST_MAX
                            + maxRadiusEstimate * ARCHIPELAGO_SCALE * SATELLITE_SCALE;
                }
                double requiredDist = maxRadiusEstimate + neighbourEffectiveRadius + MIN_ISLAND_GAP;

                double dx = rawX - nx;
                double dz = rawZ - nz;
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist >= requiredDist || dist < 1e-6) continue;

                double weight = (requiredDist - dist) / requiredDist;
                pushX += (dx / dist) * weight;
                pushZ += (dz / dist) * weight;
                anyNeighbour = true;
            }
        }

        if (!anyNeighbour) return raw;

        double pushLen = Math.sqrt(pushX * pushX + pushZ * pushZ);
        if (pushLen < 1e-6) return raw;

        int cellMinX = cellX * gridSizeChunks * 16;
        int cellMinZ = cellZ * gridSizeChunks * 16;
        int cellMaxX = cellMinX + gridSizeChunks * 16 - 1;
        int cellMaxZ = cellMinZ + gridSizeChunks * 16 - 1;

        double maxShift = (gridSizeChunks * 16) * 0.5;
        double shiftX = (pushX / pushLen) * Math.min(maxShift, (maxRadiusEstimate * 2.0 + MIN_ISLAND_GAP) * 0.5);
        double shiftZ = (pushZ / pushLen) * Math.min(maxShift, (maxRadiusEstimate * 2.0 + MIN_ISLAND_GAP) * 0.5);

        int newX = clamp((int) Math.round(rawX + shiftX), cellMinX, cellMaxX);
        int newZ = clamp((int) Math.round(rawZ + shiftZ), cellMinZ, cellMaxZ);

        return ChunkKey.of(newX, newZ);
    }

    private static int clamp(int v, int min, int max) {
        return v < min ? min : (v > max ? max : v);
    }

    private long rawCentreForCell(int cellX, int cellZ) {
        long hash = hash(cellX, cellZ);

        double chance = ((hash >>> 1) & 0xFFFFFFL) / (double) 0xFFFFFFL;
        if (chance > spawnChance) return NO_ISLAND;

        int margin  = 2;
        int range   = gridSizeChunks - margin * 2;
        if (range <= 0) range = 1;

        int offsetChunksX = margin + (int)(((hash >> 24) & 0xFFL) % range);
        int offsetChunksZ = margin + (int)(((hash >> 32) & 0xFFL) % range);

        int blockX = (cellX * gridSizeChunks + offsetChunksX) * 16 + 8;
        int blockZ = (cellZ * gridSizeChunks + offsetChunksZ) * 16 + 8;

        return ChunkKey.of(blockX, blockZ);
    }


    public boolean isArchipelagoCentre(long packedCentre) {
        if (!archipelagosEnabled) return false;
        int cx = ChunkKey.x(packedCentre);
        int cz = ChunkKey.z(packedCentre);
        long h = archipelagoHash(cx, cz);
        double roll = ((h >>> 1) & 0xFFFFFFL) / (double) 0xFFFFFFL;
        return roll < ARCHIPELAGO_CHANCE;
    }

    public boolean isSameArchipelago(int cx, int cz, int archipelagoCentreCx, int archipelagoCentreCz) {
        long centre = ChunkKey.of(archipelagoCentreCx, archipelagoCentreCz);
        if (!isArchipelagoCentre(centre)) return false;
        for (long sat : getSatellitesForCentre(centre)) {
            if (ChunkKey.x(sat) == cx && ChunkKey.z(sat) == cz) return true;
        }
        return false;
    }

    private final java.util.concurrent.ConcurrentHashMap<Long, long[]> satelliteCache = new java.util.concurrent.ConcurrentHashMap<>();

    public long[] getSatellitesForCentre(long packedCentre) {
        long[] result = satelliteCache.computeIfAbsent(packedCentre, k -> {
            int centreX = ChunkKey.x(k);
            int centreZ = ChunkKey.z(k);

            long baseHash = archipelagoHash(centreX, centreZ) ^ 0x5A7E177EL;
            int count = SATELLITE_MIN + (int) ((baseHash >>> 40) % (SATELLITE_MAX - SATELLITE_MIN + 1));

            long[] sats = new long[count];
            double angleStep = (Math.PI * 2.0) / count;

            for (int i = 0; i < count; i++) {
                long h = satelliteHash(centreX, centreZ, i);

                double jitter = (((h >>> 8) & 0xFFFFL) / (double) 0xFFFFL - 0.5) * angleStep * 0.6;
                double angle = angleStep * i + jitter;

                double distRoll = ((h >>> 24) & 0xFFFFFFL) / (double) 0xFFFFFFL;
                double dist = SATELLITE_DIST_MIN + distRoll * (SATELLITE_DIST_MAX - SATELLITE_DIST_MIN);

                int satX = centreX + (int) Math.round(Math.cos(angle) * dist);
                int satZ = centreZ + (int) Math.round(Math.sin(angle) * dist);

                sats[i] = ChunkKey.of(satX, satZ);
            }
            return sats;
        });

        if (satelliteCache.size() > 1024) {
            int toRemove = 256;
            var it = satelliteCache.keySet().iterator();
            while (it.hasNext() && toRemove > 0) {
                if (it.next() != packedCentre) {
                    it.remove();
                    toRemove--;
                }
            }
        }
        return result;
    }

    public long findArchipelagoCentreFor(int cx, int cz, int searchRadius) {
        int cellX = Math.floorDiv(cx, gridSizeChunks * 16);
        int cellZ = Math.floorDiv(cz, gridSizeChunks * 16);

        for (int dcx = -searchRadius; dcx <= searchRadius; dcx++) {
            for (int dcz = -searchRadius; dcz <= searchRadius; dcz++) {
                long centre = getCentreForCell(cellX + dcx, cellZ + dcz);
                if (centre == NO_ISLAND || !isArchipelagoCentre(centre)) continue;
                for (long sat : getSatellitesForCentre(centre)) {
                    if (ChunkKey.x(sat) == cx && ChunkKey.z(sat) == cz) return centre;
                }
            }
        }
        return NO_ISLAND;
    }


    public int gridSizeChunks() { return gridSizeChunks; }

    private long hash(int cellX, int cellZ) {
        long h = worldSeed
                ^ ((long) cellX * 341873128712L)
                ^ ((long) cellZ * 132897987541L);
        h = h ^ (h >>> 30);
        h *= 0xBF58476D1CE4E5B9L;
        h = h ^ (h >>> 27);
        h *= 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    private long archipelagoHash(int cx, int cz) {
        long h = worldSeed
                ^ ((long) cx * 668265263L)
                ^ ((long) cz * 2246822519L)
                ^ 0xA5C7112EA1L;
        h = h ^ (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h = h ^ (h >>> 33);
        h *= 0xC4CEB9FE1A85EC53L;
        return h ^ (h >>> 33);
    }

    private long satelliteHash(int centreX, int centreZ, int i) {
        long h = worldSeed
                ^ ((long) centreX * 341873128712L)
                ^ ((long) centreZ * 132897987541L)
                ^ ((long) i * 2654435761L)
                ^ 0x9E3779B97F4A7C15L;
        h = h ^ (h >>> 30);
        h *= 0xBF58476D1CE4E5B9L;
        h = h ^ (h >>> 27);
        h *= 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }
}