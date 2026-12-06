package org.example.aeroworld.worldgen.feature.vault;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.example.aeroworld.AeroWorld;
import org.example.aeroworld.worldgen.cache.BodyType;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.layer.HighIslandGenerator;
import org.example.aeroworld.worldgen.layer.UpperIslandGenerator;
import org.example.aeroworld.worldgen.noise.IslandShape;

import java.util.List;

public final class IslandVaultTrialGenerator {

    private static final BlockState BS_VAULT         = Blocks.VAULT.defaultBlockState();
    private static final BlockState BS_TRIAL_SPAWNER  = Blocks.TRIAL_SPAWNER.defaultBlockState();

    private static final int OPEN_ABOVE_BLOCKS = 3;

    private static final int CLEAR_RADIUS = 4;

    private static final int CLEAR_BELOW_BLOCKS = 1;

    private static final int CLEAR_BELOW_RADIUS = 1;

    private static final int MAX_PLACEMENT_ATTEMPTS = 48;

    private static final double MIN_SPACING = 5.0;

    private static final double STRUCTURE_EXCLUSION_RADIUS = 3.0;

    private static final double EFFECTIVE_EXCLUSION_RADIUS = STRUCTURE_EXCLUSION_RADIUS + CLEAR_RADIUS;

    private IslandVaultTrialGenerator() {
    }

    private static boolean isNonRealPreviewRegion(WorldGenLevel region) {
        return region.getClass().getName().startsWith("com.seibel.distanthorizons.");
    }

    public static void placeForIsland(WorldGenLevel region,
                                      IslandShape shape,
                                      IslandData island,
                                      double noiseDeform,
                                      VaultTrialSpawnTier tier,
                                      VaultTrialLootConfig loot,
                                      RandomSource rng,
                                      int chunkX,
                                      int chunkZ,
                                      boolean excludeTankZone,
                                      IslandVaultTrialCache.Progress progress) {

        if (isNonRealPreviewRegion(region)) return;

        while (progress.vaultsRemaining.get() > 0) {
            if (progress.vaultsRemaining.getAndUpdate(v -> v > 0 ? v - 1 : v) <= 0) break;
            BlockPos pos = findBuriedSpot(region, shape, island, noiseDeform, rng, progress.placed, chunkX, chunkZ, excludeTankZone);
            if (pos == null || !placeVault(region, pos, loot)) {
                progress.vaultsRemaining.incrementAndGet();
                if (pos == null) break;
                continue;
            }
            clearAboveBlock(region, pos);
            progress.placed.add(pos);
        }

        while (progress.trialSpawnersRemaining.get() > 0) {
            if (progress.trialSpawnersRemaining.getAndUpdate(v -> v > 0 ? v - 1 : v) <= 0) break;
            BlockPos pos = findBuriedSpot(region, shape, island, noiseDeform, rng, progress.placed, chunkX, chunkZ, excludeTankZone);
            if (pos == null || !placeTrialSpawner(region, pos, loot)) {
                progress.trialSpawnersRemaining.incrementAndGet();
                if (pos == null) break;
                continue;
            }
            clearAboveBlock(region, pos);
            progress.placed.add(pos);
        }
    }

    public static void placeForEllipsoidIsland(WorldGenLevel region,
                                               HighIslandGenerator generator,
                                               IslandData island,
                                               VaultTrialSpawnTier tier,
                                               VaultTrialLootConfig loot,
                                               RandomSource rng,
                                               int chunkX,
                                               int chunkZ,
                                               IslandVaultTrialCache.Progress progress) {

        if (isNonRealPreviewRegion(region)) return;

        while (progress.vaultsRemaining.get() > 0) {
            if (progress.vaultsRemaining.getAndUpdate(v -> v > 0 ? v - 1 : v) <= 0) break;
            BlockPos pos = findBuriedSpotEllipsoid(region, generator, island, rng, progress.placed, chunkX, chunkZ);
            if (pos == null || !placeVault(region, pos, loot)) {
                progress.vaultsRemaining.incrementAndGet();
                if (pos == null) break;
                continue;
            }
            clearAboveBlock(region, pos);
            progress.placed.add(pos);
        }

        while (progress.trialSpawnersRemaining.get() > 0) {
            if (progress.trialSpawnersRemaining.getAndUpdate(v -> v > 0 ? v - 1 : v) <= 0) break;
            BlockPos pos = findBuriedSpotEllipsoid(region, generator, island, rng, progress.placed, chunkX, chunkZ);
            if (pos == null || !placeTrialSpawner(region, pos, loot)) {
                progress.trialSpawnersRemaining.incrementAndGet();
                if (pos == null) break;
                continue;
            }
            clearAboveBlock(region, pos);
            progress.placed.add(pos);
        }
    }

    public static void placeForJellyfishIsland(WorldGenLevel region,
                                               UpperIslandGenerator generator,
                                               IslandData island,
                                               VaultTrialSpawnTier tier,
                                               VaultTrialLootConfig loot,
                                               RandomSource rng,
                                               int chunkX,
                                               int chunkZ,
                                               IslandVaultTrialCache.Progress progress) {

        if (isNonRealPreviewRegion(region)) return;

        while (progress.vaultsRemaining.get() > 0) {
            if (progress.vaultsRemaining.getAndUpdate(v -> v > 0 ? v - 1 : v) <= 0) break;
            BlockPos pos = findBuriedSpotCap(region, generator, island, rng, progress.placed, chunkX, chunkZ);
            if (pos == null || !placeVault(region, pos, loot)) {
                progress.vaultsRemaining.incrementAndGet();
                if (pos == null) break;
                continue;
            }
            clearAboveBlock(region, pos);
            progress.placed.add(pos);
        }

        while (progress.trialSpawnersRemaining.get() > 0) {
            if (progress.trialSpawnersRemaining.getAndUpdate(v -> v > 0 ? v - 1 : v) <= 0) break;
            BlockPos pos = findBuriedSpotCap(region, generator, island, rng, progress.placed, chunkX, chunkZ);
            if (pos == null || !placeTrialSpawner(region, pos, loot)) {
                progress.trialSpawnersRemaining.incrementAndGet();
                if (pos == null) break;
                continue;
            }
            clearAboveBlock(region, pos);
            progress.placed.add(pos);
        }
    }

    private static final double ELLIPSOID_INNER_XZ_SQ = 0.7 * 0.7;

    private static final double CAP_INNER_RADIUS_FACTOR = 0.7;


    private static BlockPos findBuriedSpot(WorldGenLevel region,
                                           IslandShape shape,
                                           IslandData island,
                                           double noiseDeform,
                                           RandomSource rng,
                                           List<BlockPos> alreadyPlaced,
                                           int chunkX,
                                           int chunkZ,
                                           boolean excludeTankZone) {

        double innerRadius = island.radius * 0.7;
        double exclusionRadius = excludeTankZone ? EFFECTIVE_EXCLUSION_RADIUS : 0.0;

        for (int attempt = 0; attempt < MAX_PLACEMENT_ATTEMPTS; attempt++) {
            int wx = (chunkX << 4) + rng.nextInt(16);
            int wz = (chunkZ << 4) + rng.nextInt(16);


            double distFromCentreSq = (double)(wx - island.cx) * (wx - island.cx)
                    + (double)(wz - island.cz) * (wz - island.cz);
            if (distFromCentreSq < exclusionRadius * exclusionRadius) continue;

            if (distFromCentreSq > innerRadius * innerRadius) continue;

            IslandShape.XZCache xz = shape.precomputeXZ(
                    wx, wz, island.cx, island.cz, island.radius, noiseDeform,
                    island.shapeNoiseIntensity, island.shapeProfile);

            if (!shape.isSolid(island.topY, island.bottomY, island.topY, xz)) continue;
            int surfaceY = binarySearchTopSurface(shape, island, xz);
            if (surfaceY < island.bottomY) continue;

            int wy = surfaceY;
            if (wy <= island.bottomY) continue;

            if (!shape.isSolid(wy - 1, island.bottomY, island.topY, xz)) continue;
            if (!shape.isSolid(wy - 2, island.bottomY, island.topY, xz)) continue;

            BlockPos candidate = new BlockPos(wx, wy, wz);
            if (tooClose(candidate, alreadyPlaced)) continue;

            return candidate;
        }
        return null;
    }

    private static BlockPos findBuriedSpotEllipsoid(WorldGenLevel region,
                                                    HighIslandGenerator generator,
                                                    IslandData island,
                                                    RandomSource rng,
                                                    List<BlockPos> alreadyPlaced,
                                                    int chunkX,
                                                    int chunkZ) {
        if (island.bodyType == BodyType.METEORITE) {
            return findBuriedSpotMeteoriteCavityFloor(generator, island, rng, alreadyPlaced, chunkX, chunkZ);
        }
        return findBuriedSpotPlanet(generator, island, rng, alreadyPlaced, chunkX, chunkZ);
    }

    private static BlockPos findBuriedSpotPlanet(HighIslandGenerator generator,
                                                 IslandData island,
                                                 RandomSource rng,
                                                 List<BlockPos> alreadyPlaced,
                                                 int chunkX,
                                                 int chunkZ) {
        double planetR = island.ellipsoidAxes[0];
        int cy = island.centerY();

        for (int attempt = 0; attempt < MAX_PLACEMENT_ATTEMPTS; attempt++) {
            int wx = (chunkX << 4) + rng.nextInt(16);
            int wz = (chunkZ << 4) + rng.nextInt(16);

            double distFromCentreSq = (double) (wx - island.cx) * (wx - island.cx)
                    + (double) (wz - island.cz) * (wz - island.cz);
            if (distFromCentreSq > planetR * 0.9 * planetR * 0.9) continue;

            double xzSq = generator.computeXZSq(wx, wz, island);
            if (xzSq > ELLIPSOID_INNER_XZ_SQ) continue;

            int surfaceY = generator.getEllipsoidTopY(wx, wz, island);
            if (surfaceY < island.bottomY) continue;

            int wy = surfaceY;
            if (wy <= cy) continue;
            if (wy <= island.bottomY) continue;

            int columnBottomY = generator.getEllipsoidBottomY(wx, wz, island);
            if (wy - 2 < columnBottomY) continue;

            BlockPos candidate = new BlockPos(wx, wy, wz);
            if (tooClose(candidate, alreadyPlaced)) continue;

            return candidate;
        }
        return null;
    }

    private static final int MIN_HEADROOM_ABOVE_FLOOR = 5;

    private static BlockPos findBuriedSpotMeteoriteCavityFloor(HighIslandGenerator generator,
                                                               IslandData island,
                                                               RandomSource rng,
                                                               List<BlockPos> alreadyPlaced,
                                                               int chunkX,
                                                               int chunkZ) {
        for (int attempt = 0; attempt < MAX_PLACEMENT_ATTEMPTS; attempt++) {
            int wx = (chunkX << 4) + rng.nextInt(16);
            int wz = (chunkZ << 4) + rng.nextInt(16);

            int floorY = generator.getMeteoriteCavityBottomY(wx, wz, island);
            if (floorY > island.topY) continue;

            int ceilY = generator.getMeteoriteCavityTopY(wx, wz, island);
            if (ceilY < island.bottomY) continue;

            if (ceilY - floorY < MIN_HEADROOM_ABOVE_FLOOR) continue;

            int wy = floorY;
            if (wy < island.bottomY || wy > island.topY) continue;

            BlockPos candidate = new BlockPos(wx, wy, wz);
            if (tooClose(candidate, alreadyPlaced)) continue;

            return candidate;
        }
        return null;
    }

    private static BlockPos findBuriedSpotCap(WorldGenLevel region,
                                              UpperIslandGenerator generator,
                                              IslandData island,
                                              RandomSource rng,
                                              List<BlockPos> alreadyPlaced,
                                              int chunkX,
                                              int chunkZ) {

        double innerRadius = island.radius * CAP_INNER_RADIUS_FACTOR;

        for (int attempt = 0; attempt < MAX_PLACEMENT_ATTEMPTS; attempt++) {
            int wx = (chunkX << 4) + rng.nextInt(16);
            int wz = (chunkZ << 4) + rng.nextInt(16);

            double distFromCentreSq = (double) (wx - island.cx) * (wx - island.cx)
                    + (double) (wz - island.cz) * (wz - island.cz);
            if (distFromCentreSq > innerRadius * innerRadius) continue;

            int surfaceY = generator.getCapTopY(wx, wz, island);
            if (surfaceY < island.bottomY) continue;

            int wy = surfaceY;
            if (wy <= island.bottomY) continue;

            int capBottomY = generator.getCapBottomY(wx, wz, island);
            if (wy - 2 < capBottomY) continue;

            BlockPos candidate = new BlockPos(wx, wy, wz);
            if (tooClose(candidate, alreadyPlaced)) continue;

            return candidate;
        }
        return null;
    }

    private static boolean tooClose(BlockPos candidate, List<BlockPos> placed) {
        for (BlockPos p : placed) {
            if (p.distSqr(candidate) < MIN_SPACING * MIN_SPACING) return true;
        }
        return false;
    }

    private static int binarySearchTopSurface(IslandShape shape, IslandData island, IslandShape.XZCache xz) {
        int lo = island.bottomY, hi = island.topY;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (shape.isSolid(mid, island.bottomY, island.topY, xz)) lo = mid;
            else hi = mid - 1;
        }
        if (shape.isSolid(lo + 1, island.bottomY, island.topY, xz)) return island.bottomY - 1;
        return lo;
    }

    private static void clearAboveBlock(WorldGenLevel region, BlockPos pos) {
        BlockPos.MutableBlockPos cursor = pos.mutable();
        int radiusSq = CLEAR_RADIUS * CLEAR_RADIUS;
        int belowRadiusSq = CLEAR_BELOW_RADIUS * CLEAR_BELOW_RADIUS;
        for (int dy = -CLEAR_BELOW_BLOCKS; dy <= OPEN_ABOVE_BLOCKS; dy++) {
            for (int dx = -CLEAR_RADIUS; dx <= CLEAR_RADIUS; dx++) {
                for (int dz = -CLEAR_RADIUS; dz <= CLEAR_RADIUS; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    if (dx * dx + dy * dy + dz * dz > radiusSq) continue;
                    if (dy < 0 && dx * dx + dz * dz > belowRadiusSq) continue;
                    cursor.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (!region.getBlockState(cursor).isAir()) {
                        region.setBlock(cursor, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
    }


    private static boolean placeVault(WorldGenLevel region, BlockPos pos, VaultTrialLootConfig loot) {
        CompoundTag config = new CompoundTag();
        config.putString("loot_table", loot.vaultLootNormal().toString());
        CompoundTag keyItem = new CompoundTag();
        keyItem.putString("id", "minecraft:trial_key");
        keyItem.putInt("count", 1);
        config.put("key_item", keyItem);

        CompoundTag root = new CompoundTag();
        root.put("config", config);

        return placeBlockWithEntity(region, pos, BS_VAULT, root);
    }

    private static boolean placeTrialSpawner(WorldGenLevel region, BlockPos pos, VaultTrialLootConfig loot) {
        CompoundTag root = new CompoundTag();

        CompoundTag normalConfig = buildSpawnerConfig(loot.trialLootNormal(), loot.spawnPotentials(), false);
        CompoundTag ominousConfig = buildSpawnerConfig(loot.trialLootOminous(), loot.spawnPotentials(), true);

        root.put("normal_config", normalConfig);
        root.put("ominous_config", ominousConfig);

        return placeBlockWithEntity(region, pos, BS_TRIAL_SPAWNER, root);
    }

    private static CompoundTag buildSpawnerConfig(ResourceLocation lootTable,
                                                  List<VaultTrialLootConfig.SpawnPotential> spawnPotentials,
                                                  boolean ominous) {
        CompoundTag cfg = new CompoundTag();

        ListTag potentials = new ListTag();
        for (VaultTrialLootConfig.SpawnPotential sp : spawnPotentials) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("weight", sp.weight());
            CompoundTag data = new CompoundTag();
            CompoundTag entity = new CompoundTag();
            entity.putString("id", sp.entityId().toString());
            data.put("entity", entity);
            entry.put("data", data);
            potentials.add(entry);
        }
        cfg.put("spawn_potentials", potentials);

        ListTag ejectList = new ListTag();
        CompoundTag ejectEntry = new CompoundTag();
        ejectEntry.putString("data", lootTable.toString());
        ejectEntry.putInt("weight", 1);
        ejectList.add(ejectEntry);
        cfg.put("loot_tables_to_eject", ejectList);

        cfg.putInt("spawn_range", 4);
        cfg.putFloat("total_mobs", ominous ? 9.0f : 6.0f);
        cfg.putFloat("simultaneous_mobs", ominous ? 3.0f : 2.0f);
        cfg.putFloat("total_mobs_added_per_player", 2.0f);
        cfg.putFloat("simultaneous_mobs_added_per_player", 1.0f);
        cfg.putInt("ticks_between_spawn", 40);

        return cfg;
    }

    private static boolean placeBlockWithEntity(WorldGenLevel region, BlockPos pos,
                                                BlockState state, CompoundTag tag) {
        boolean written = region.setBlock(pos, state, 3);
        if (!written || !region.getBlockState(pos).is(state.getBlock())) {
            return false;
        }

        if (!(state.getBlock() instanceof EntityBlock entityBlock)) {
            return false;
        }

        BlockEntity be = entityBlock.newBlockEntity(pos, state);
        if (be == null) {
            return false;
        }

        be.loadWithComponents(tag, region.registryAccess());

        net.minecraft.world.level.chunk.ChunkAccess chunk = region.getChunk(pos);
        chunk.setBlockEntity(be);
        be.setChanged();
        return true;
    }
}