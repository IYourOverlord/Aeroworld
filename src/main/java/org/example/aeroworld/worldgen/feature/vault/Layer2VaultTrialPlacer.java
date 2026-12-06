package org.example.aeroworld.worldgen.feature.vault;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.example.aeroworld.AeroWorld;
import org.example.aeroworld.worldgen.cache.ChunkIslandCache;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.layer.LowerIslandGenerator;
import org.example.aeroworld.worldgen.noise.IslandPlacer;
import org.example.aeroworld.worldgen.noise.IslandShape;

import it.unimi.dsi.fastutil.longs.LongArrayList;

public final class Layer2VaultTrialPlacer {

    private static final double POOR_CHANCE   = 0.50;
    private static final double MEDIUM_CHANCE = 0.35;

    private static final double SATELLITE_SPAWN_CHANCE = 0.25;

    private static final double NOISE_DEFORM = 18.0;

    private final long worldSeed;
    private final ChunkIslandCache sharedChunkCache;
    private final IslandVaultTrialCache sharedVaultTrialCache;

    public Layer2VaultTrialPlacer(long worldSeed, ChunkIslandCache sharedChunkCache,
                                  IslandVaultTrialCache sharedVaultTrialCache) {
        this.worldSeed = worldSeed;
        this.sharedChunkCache = sharedChunkCache;
        this.sharedVaultTrialCache = sharedVaultTrialCache;
    }

    public void placeForChunk(WorldGenLevel region, ChunkAccess chunk,
                              LowerIslandGenerator generator, IslandShape shape) {

        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;

        LongArrayList centres = sharedChunkCache.get(
                LowerIslandGenerator.LAYER_ID, chunkX, chunkZ,
                key -> generator.getPlacer().getIslandCentresForChunk(chunkX, chunkZ, generator.getSearchRadius()));

        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            int islandBlockX = ChunkKey.x(packed);
            int islandBlockZ = ChunkKey.z(packed);

            IslandPlacer placer = generator.getPlacer();
            boolean isSatellite = placer.findArchipelagoCentreFor(
                    islandBlockX, islandBlockZ, generator.getSearchRadius())
                    != IslandPlacer.NO_ISLAND;
            boolean isArchipelagoCentre = !isSatellite && placer.isArchipelagoCentre(packed);
            boolean isArchipelagoIsland = isArchipelagoCentre || isSatellite;

            if (isSatellite && !rollSatelliteSpawn(islandBlockX, islandBlockZ)) continue;

            IslandData island = generator.getIslandData(islandBlockX, islandBlockZ);

            if (!chunkIntersectsRadius(chunkX, chunkZ, islandBlockX, islandBlockZ, island.radius)) continue;

            VaultTrialSpawnTier tier;
            if (isArchipelagoCentre) {
                tier = VaultTrialSpawnTier.MEDIUM;
            } else if (isSatellite) {
                tier = VaultTrialSpawnTier.POOR;
            } else {
                tier = pickTier(islandBlockX, islandBlockZ);
            }
            IslandVaultTrialCache.Progress progress = sharedVaultTrialCache.getOrCreate(
                    LowerIslandGenerator.LAYER_ID, islandBlockX, islandBlockZ, tier.vaultCount(), tier.trialSpawnerCount(),
                    null);
            if (progress.isComplete()) continue;

            RandomSource rng = RandomSource.create(
                    worldSeed
                            ^ ((long) islandBlockX * 341873128712L)
                            ^ ((long) islandBlockZ * 132897987541L)
                            ^ 0xFACE5EEDL
                            ^ ((long) chunkX * 0x9E3779B97F4A7C15L)
                            ^ ((long) chunkZ * 0xC2B2AE3D27D4EB4FL));

            IslandVaultTrialGenerator.placeForIsland(
                    region, shape, island, NOISE_DEFORM, tier, VaultTrialLootConfig.LAYER_2, rng,
                    chunkX, chunkZ, !isArchipelagoIsland, progress);

        }
    }

    private static boolean chunkIntersectsRadius(int chunkX, int chunkZ, int cx, int cz, double radius) {
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        int nearestX = Math.max(minX, Math.min(cx, minX + 15));
        int nearestZ = Math.max(minZ, Math.min(cz, minZ + 15));
        double dx = nearestX - cx;
        double dz = nearestZ - cz;
        return dx * dx + dz * dz <= radius * radius;
    }

    private boolean rollSatelliteSpawn(int islandBlockX, int islandBlockZ) {
        long h = worldSeed
                ^ ((long) islandBlockX * 2246822519L)
                ^ ((long) islandBlockZ * 3266489917L)
                ^ 0x5A7E177EL;
        h = h ^ (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h = h ^ (h >>> 33);
        double roll = ((h >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
        return roll < SATELLITE_SPAWN_CHANCE;
    }

    public static VaultTrialSpawnTier archipelagoCentreTier() {
        return VaultTrialSpawnTier.MEDIUM;
    }

    public static VaultTrialSpawnTier satelliteTier() {
        return VaultTrialSpawnTier.POOR;
    }

    private VaultTrialSpawnTier pickTier(int islandBlockX, int islandBlockZ) {
        return pickTierStatic(worldSeed, islandBlockX, islandBlockZ, POOR_CHANCE, MEDIUM_CHANCE);
    }

    public static VaultTrialSpawnTier pickTierStatic(long worldSeed, int islandBlockX, int islandBlockZ) {
        return pickTierStatic(worldSeed, islandBlockX, islandBlockZ, POOR_CHANCE, MEDIUM_CHANCE);
    }

    private static VaultTrialSpawnTier pickTierStatic(long worldSeed, int islandBlockX, int islandBlockZ,
                                                      double poorChance, double mediumChance) {
        long h = worldSeed
                ^ ((long) islandBlockX * 668265263L)
                ^ ((long) islandBlockZ * 341873128712L)
                ^ 0x51ED270B7DBL;
        h = h ^ (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h = h ^ (h >>> 33);

        double roll = ((h >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);

        if (roll < poorChance) return VaultTrialSpawnTier.POOR;
        if (roll < poorChance + mediumChance) return VaultTrialSpawnTier.MEDIUM;
        return VaultTrialSpawnTier.RICH;
    }
}