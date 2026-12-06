package org.example.aeroworld.worldgen.layer;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.example.aeroworld.AeroWorld;
import org.example.aeroworld.worldgen.cache.ChunkIslandCache;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.feature.vault.VaultTrialSpawnTier;
import org.example.aeroworld.worldgen.feature.vault.Layer2VaultTrialPlacer;
import org.example.aeroworld.worldgen.noise.IslandPlacer;
import org.example.aeroworld.worldgen.noise.IslandShape;

import java.util.List;

public final class Layer2StructurePlacer {

    private static final ResourceLocation TANK_ID =
            ResourceLocation.fromNamespaceAndPath("physical_structures", "tank21");

    private final long worldSeed;
    private final ChunkIslandCache sharedChunkCache;

    public Layer2StructurePlacer(long worldSeed) {
        this(worldSeed, new ChunkIslandCache());
    }

    public Layer2StructurePlacer(long worldSeed, ChunkIslandCache sharedChunkCache) {
        this.worldSeed = worldSeed;
        this.sharedChunkCache = sharedChunkCache;
    }

    public void placeForChunk(ChunkAccess chunk,
                              LowerIslandGenerator generator,
                              RandomSource rng) {

        if (AeroWorld.structureScheduler == null) return;

        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;

        LongArrayList centres = sharedChunkCache.get(
                LowerIslandGenerator.LAYER_ID, chunkX, chunkZ,
                key -> generator.getPlacer().getIslandCentresForChunk(chunkX, chunkZ, generator.getSearchRadius()));

        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            int islandBlockX = ChunkKey.x(packed);
            int islandBlockZ = ChunkKey.z(packed);

            if ((islandBlockX >> 4) != chunkX || (islandBlockZ >> 4) != chunkZ) continue;

            IslandPlacer placer = generator.getPlacer();
            boolean isArchipelagoIsland = placer.isArchipelagoCentre(packed)
                    || placer.findArchipelagoCentreFor(islandBlockX, islandBlockZ, generator.getSearchRadius())
                    != IslandPlacer.NO_ISLAND;
            if (isArchipelagoIsland) continue;

            VaultTrialSpawnTier tier = Layer2VaultTrialPlacer.pickTierStatic(worldSeed, islandBlockX, islandBlockZ);
            if (tier != VaultTrialSpawnTier.RICH) continue;

            AeroWorld.structureScheduler.enqueue(islandBlockX, islandBlockZ, TANK_ID);

        }
    }
}