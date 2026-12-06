package org.example.aeroworld.worldgen.feature.vault;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.example.aeroworld.AeroWorld;
import org.example.aeroworld.worldgen.cache.ChunkIslandCache;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.layer.UpperIslandGenerator;

import it.unimi.dsi.fastutil.longs.LongArrayList;

public final class Layer4VaultTrialPlacer {

    private static final double POOR_CHANCE   = 0.50;
    private static final double MEDIUM_CHANCE = 0.35;

    private static final long L4_RNG_SALT = 0x2468BDF135790CEL;

    private final long worldSeed;
    private final ChunkIslandCache sharedChunkCache;
    private final IslandVaultTrialCache sharedVaultTrialCache;

    public Layer4VaultTrialPlacer(long worldSeed, ChunkIslandCache sharedChunkCache,
                                  IslandVaultTrialCache sharedVaultTrialCache) {
        this.worldSeed = worldSeed;
        this.sharedChunkCache = sharedChunkCache;
        this.sharedVaultTrialCache = sharedVaultTrialCache;
    }

    public void placeForChunk(WorldGenLevel region, ChunkAccess chunk,
                              UpperIslandGenerator generator) {

        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;

        LongArrayList centres = sharedChunkCache.get(
                UpperIslandGenerator.LAYER_ID, chunkX, chunkZ,
                key -> generator.getPlacer().getIslandCentresForChunk(chunkX, chunkZ, generator.getSearchRadius()));

        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            int islandBlockX = ChunkKey.x(packed);
            int islandBlockZ = ChunkKey.z(packed);

            IslandData island = generator.getIslandData(islandBlockX, islandBlockZ);

            if (!chunkIntersectsRadius(chunkX, chunkZ, islandBlockX, islandBlockZ, island.radius)) continue;

            VaultTrialSpawnTier tier = pickTier(islandBlockX, islandBlockZ);

            IslandVaultTrialCache.Progress progress = sharedVaultTrialCache.getOrCreate(
                    UpperIslandGenerator.LAYER_ID, islandBlockX, islandBlockZ, tier.vaultCount(), tier.trialSpawnerCount());
            if (progress.isComplete()) continue;

            RandomSource rng = RandomSource.create(
                    worldSeed
                            ^ ((long) islandBlockX * 341873128712L)
                            ^ ((long) islandBlockZ * 132897987541L)
                            ^ 0xFACE5EEDL
                            ^ L4_RNG_SALT
                            ^ ((long) chunkX * 0x9E3779B97F4A7C15L)
                            ^ ((long) chunkZ * 0xC2B2AE3D27D4EB4FL));

            IslandVaultTrialGenerator.placeForJellyfishIsland(
                    region, generator, island, tier, VaultTrialLootConfig.LAYER_4, rng,
                    chunkX, chunkZ, progress);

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

    private VaultTrialSpawnTier pickTier(int islandBlockX, int islandBlockZ) {
        long h = worldSeed
                ^ ((long) islandBlockX * 668265263L)
                ^ ((long) islandBlockZ * 341873128712L)
                ^ 0x51ED270B7DBL
                ^ L4_RNG_SALT;
        h = h ^ (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h = h ^ (h >>> 33);

        double roll = ((h >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);

        if (roll < POOR_CHANCE) return VaultTrialSpawnTier.POOR;
        if (roll < POOR_CHANCE + MEDIUM_CHANCE) return VaultTrialSpawnTier.MEDIUM;
        return VaultTrialSpawnTier.RICH;
    }
}