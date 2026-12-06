package org.example.aeroworld.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.example.aeroworld.AeroWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ShorelineWaveHandler {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ShorelineWaveHandler.class);


    private static final int CELL = 4;

    private static final int SEARCH_RADIUS_CELLS = 10;

    private static final int TICK_INTERVAL = 10;

    private static final int CYCLE_TICKS = 100;

    private static final int WAVE_DEPTH = 7;

    private static final int STEP_DELAY_TICKS = 3;

    private static final int RETREAT_STEP_DELAY_TICKS = 3;

    private static final int HOLD_TICKS = 40;

    private static final int MIN_Y_FILTER = -10;
    private static final int MAX_Y_FILTER = 90;


    private static final int PLACE_FLAGS = 2;

    private static final int REMOVE_FLAGS = 2;


    private long nextWaveId = 1;

    private record WaveBlock(
            BlockPos pos,
            int level,
            long placementTime,
            long removalTime
    ) {
    }

    private record Wave(
            long id,
            ServerLevel level,
            List<WaveBlock> blocks,
            long endTime,
            int minX,
            int maxX,
            int minZ,
            int maxZ,
            int y
    ) {
    }

    private final Deque<Wave> activeWaves = new ArrayDeque<>();

    private final Map<ServerLevel, Map<BlockPos, Long>> ownedWaterBlocks =
            new HashMap<>();


    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post event) {

        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        if (!level.tickRateManager().runsNormally()) {
            return;
        }

        if (!level.dimensionTypeRegistration()
                .unwrapKey()
                .map(key ->
                        key.location()
                                .getNamespace()
                                .equals(AeroWorld.MOD_ID))
                .orElse(false)) {
            return;
        }

        long gameTime = level.getGameTime();

        processWaves(level, gameTime);

        if (gameTime % TICK_INTERVAL != 0) {
            return;
        }

        for (ServerPlayer player : level.players()) {

            spawnNear(
                    level,
                    player.blockPosition(),
                    gameTime
            );
        }
    }


    private void processWaves(
            ServerLevel level,
            long gameTime
    ) {

        if (activeWaves.isEmpty()) {
            return;
        }

        List<Wave> finishedWaves = new ArrayList<>();

        for (Wave wave : activeWaves) {

            if (wave.level() != level) {
                continue;
            }

            processSingleWave(
                    wave,
                    level,
                    gameTime
            );

            if (gameTime >= wave.endTime()) {
                finishedWaves.add(wave);
            }
        }

        for (Wave wave : finishedWaves) {

            activeWaves.remove(wave);

            spongeCleanup(wave, level);

            Map<BlockPos, Long> ownership =
                    ownedWaterBlocks.get(wave.level());

            if (ownership != null) {

                ownership.entrySet().removeIf(
                        entry -> entry.getValue() == wave.id()
                );

                if (ownership.isEmpty()) {
                    ownedWaterBlocks.remove(wave.level());
                }
            }
        }
    }

    private void spongeCleanup(
            Wave wave,
            ServerLevel level
    ) {

        BlockPos.MutableBlockPos pos =
                new BlockPos.MutableBlockPos();

        for (int x = wave.minX(); x <= wave.maxX(); x++) {

            for (int z = wave.minZ(); z <= wave.maxZ(); z++) {

                pos.set(x, wave.y(), z);

                if (!level.hasChunkAt(pos)) {
                    continue;
                }

                if (level.getBlockState(pos).is(Blocks.WATER)) {

                    level.setBlock(
                            pos,
                            Blocks.AIR.defaultBlockState(),
                            REMOVE_FLAGS
                    );
                }
            }
        }
    }

    private void processSingleWave(
            Wave wave,
            ServerLevel level,
            long gameTime
    ) {

        for (WaveBlock block : wave.blocks()) {

            if (block.removalTime() <= gameTime) {

                removeWaveBlock(wave, block, level);

                continue;
            }

            if (block.placementTime() > gameTime) {
                continue;
            }

            if (isOwnedByWave(level, block.pos(), wave.id())) {
                continue;
            }

            placeWaveBlock(wave, block, level);
        }
    }


    private void placeWaveBlock(
            Wave wave,
            WaveBlock block,
            ServerLevel level
    ) {

        BlockPos pos = block.pos();

        if (!level.hasChunkAt(pos)) {
            return;
        }

        Map<BlockPos, Long> existingOwnership =
                ownedWaterBlocks.get(level);

        if (existingOwnership != null) {

            Long existingOwner =
                    existingOwnership.get(pos);

            if (existingOwner != null
                    && existingOwner != wave.id()) {
                return;
            }
        }

        if (!level.getBlockState(pos).isAir()) {
            return;
        }

        BlockState waterState =
                Blocks.WATER.defaultBlockState()
                        .setValue(
                                LiquidBlock.LEVEL,
                                block.level()
                        );

        level.setBlock(
                pos,
                waterState,
                PLACE_FLAGS
        );

        if (!level.getBlockState(pos).is(Blocks.WATER)) {
            return;
        }

        ownedWaterBlocks
                .computeIfAbsent(
                        level,
                        ignored -> new HashMap<>()
                )
                .put(
                        pos.immutable(),
                        wave.id()
                );
    }


    private void removeWaveBlock(
            Wave wave,
            WaveBlock block,
            ServerLevel level
    ) {

        BlockPos pos = block.pos();

        Map<BlockPos, Long> ownership =
                ownedWaterBlocks.get(level);

        if (ownership == null) {
            return;
        }

        Long owner = ownership.get(pos);

        if (owner == null || owner != wave.id()) {
            return;
        }

        if (!level.hasChunkAt(pos)) {
            return;
        }

        BlockState current =
                level.getBlockState(pos);

        if (!current.is(Blocks.WATER)) {

            ownership.remove(pos);

            return;
        }

        level.setBlock(
                pos,
                Blocks.AIR.defaultBlockState(),
                REMOVE_FLAGS
        );

        ownership.remove(pos);
    }


    private boolean isOwnedByWave(
            ServerLevel level,
            BlockPos pos,
            long waveId
    ) {

        Map<BlockPos, Long> ownership =
                ownedWaterBlocks.get(level);

        if (ownership == null) {
            return false;
        }

        Long owner = ownership.get(pos);

        if (owner == null || owner != waveId) {
            return false;
        }

        if (!level.getBlockState(pos).is(Blocks.WATER)) {

            ownership.remove(pos);

            return false;
        }

        return true;
    }


    private void spawnNear(
            ServerLevel level,
            BlockPos center,
            long gameTime
    ) {

        long seed = level.getSeed();

        int baseCellX =
                Math.floorDiv(
                        center.getX(),
                        CELL
                );

        int baseCellZ =
                Math.floorDiv(
                        center.getZ(),
                        CELL
                );

        for (int dcx = -SEARCH_RADIUS_CELLS;
             dcx <= SEARCH_RADIUS_CELLS;
             dcx++) {

            for (int dcz = -SEARCH_RADIUS_CELLS;
                 dcz <= SEARCH_RADIUS_CELLS;
                 dcz++) {

                int cellX =
                        baseCellX + dcx;

                int cellZ =
                        baseCellZ + dcz;

                long hash =
                        cellHash(
                                cellX,
                                cellZ,
                                seed
                        );

                long phaseOffset =
                        Long.remainderUnsigned(
                                hash >>> 32,
                                CYCLE_TICKS
                        );

                long phase =
                        Math.floorMod(
                                gameTime + phaseOffset,
                                (long) CYCLE_TICKS
                        );

                if (phase >= TICK_INTERVAL) {
                    continue;
                }

                int ox =
                        (int) Long.remainderUnsigned(
                                hash,
                                CELL
                        );

                int oz =
                        (int) Long.remainderUnsigned(
                                hash >>> 16,
                                CELL
                        );

                int wx =
                        cellX * CELL + ox;

                int wz =
                        cellZ * CELL + oz;

                BlockPos probe =
                        new BlockPos(
                                wx,
                                64,
                                wz
                        );

                if (!level.hasChunkAt(probe)) {
                    continue;
                }

                int topY =
                        level.getHeight(
                                Heightmap.Types.WORLD_SURFACE,
                                wx,
                                wz
                        ) - 1;

                if (topY < MIN_Y_FILTER
                        || topY > MAX_Y_FILTER) {
                    continue;
                }

                BlockPos waterPos =
                        new BlockPos(
                                wx,
                                topY,
                                wz
                        );

                if (!level.getBlockState(waterPos)
                        .is(Blocks.WATER)) {
                    continue;
                }

                BlockPos aboveWater =
                        waterPos.above();

                if (!level.getBlockState(aboveWater)
                        .isAir()) {
                    continue;
                }

                ShoreDirection shoreDirection =
                        findShoreDirection(
                                level,
                                waterPos
                        );

                if (shoreDirection == null) {
                    continue;
                }

                if (hasNearbyActiveWave(
                        level,
                        aboveWater
                )) {
                    continue;
                }

                Wave wave =
                        createWave(
                                level,
                                aboveWater,
                                waterPos.getY(),
                                shoreDirection,
                                gameTime
                        );

                if (wave != null) {
                    activeWaves.addLast(wave);
                }
            }
        }
    }


    private boolean hasNearbyActiveWave(
            ServerLevel level,
            BlockPos start
    ) {

        for (Wave wave : activeWaves) {

            if (wave.level() != level) {
                continue;
            }

            for (WaveBlock block : wave.blocks()) {

                BlockPos pos = block.pos();

                if (Math.abs(pos.getX() - start.getX()) <= WAVE_DEPTH
                        && Math.abs(pos.getZ() - start.getZ()) <= WAVE_DEPTH) {

                    return true;
                }
            }
        }

        return false;
    }


    private record ShoreDirection(int dx, int dz) {
    }

    private Wave createWave(
            ServerLevel level,
            BlockPos startAbove,
            int shoreY,
            ShoreDirection shoreDirection,
            long gameTime
    ) {

        Set<Long> visited =
                new HashSet<>();

        visited.add(
                packXZ(
                        startAbove.getX(),
                        startAbove.getZ()
                )
        );

        List<BlockPos> current =
                new ArrayList<>();

        current.add(
                startAbove.immutable()
        );

        List<List<BlockPos>> rawRings =
                new ArrayList<>();

        rawRings.add(
                List.of(startAbove.immutable())
        );

        int startX = startAbove.getX();
        int startZ = startAbove.getZ();

        for (int depth = 1;
             depth <= WAVE_DEPTH
                     && !current.isEmpty();
             depth++) {

            List<BlockPos> next =
                    new ArrayList<>();

            List<BlockPos> ring =
                    new ArrayList<>();

            for (BlockPos currentPos : current) {

                for (int dx = -1; dx <= 1; dx++) {

                    for (int dz = -1; dz <= 1; dz++) {

                        if (dx == 0 && dz == 0) {
                            continue;
                        }

                        if (dx != 0 && dz != 0) {
                            continue;
                        }

                        int nx =
                                currentPos.getX() + dx;

                        int nz =
                                currentPos.getZ() + dz;

                        int offsetX = nx - startX;
                        int offsetZ = nz - startZ;

                        int dot =
                                offsetX * shoreDirection.dx()
                                        + offsetZ * shoreDirection.dz();

                        if (dot < 0) {
                            continue;
                        }

                        long key =
                                packXZ(nx, nz);

                        if (!visited.add(key)) {
                            continue;
                        }

                        int topY =
                                level.getHeight(
                                        Heightmap.Types.WORLD_SURFACE,
                                        nx,
                                        nz
                                ) - 1;

                        if (topY < MIN_Y_FILTER
                                || topY > MAX_Y_FILTER) {
                            continue;
                        }

                        if (Math.abs(topY - shoreY) > 1) {
                            continue;
                        }

                        BlockPos ground =
                                new BlockPos(nx, topY, nz);

                        boolean isWaterGround =
                                level.getBlockState(ground)
                                        .is(Blocks.WATER);

                        boolean isDry =
                                isDryGround(level, ground);

                        if (!isWaterGround && !isDry) {
                            continue;
                        }

                        BlockPos waterBlock =
                                ground.above().immutable();

                        ring.add(waterBlock);
                        next.add(waterBlock);
                    }
                }
            }

            if (!ring.isEmpty()) {
                rawRings.add(ring);
            }

            current = next;
        }

        if (rawRings.size() <= 1) {
            return null;
        }

        long waveId =
                nextWaveId++;

        int ringCount = rawRings.size();

        long lastPlacementTime =
                gameTime
                        + (long) (ringCount - 1) * STEP_DELAY_TICKS;

        long retreatStartTime =
                lastPlacementTime + HOLD_TICKS;

        List<WaveBlock> blocks =
                new ArrayList<>();

        int boxMinX = Integer.MAX_VALUE;
        int boxMaxX = Integer.MIN_VALUE;
        int boxMinZ = Integer.MAX_VALUE;
        int boxMaxZ = Integer.MIN_VALUE;

        for (int i = 0; i < ringCount; i++) {

            int fluidLevel =
                    Math.min(i, 7);

            long placementTime =
                    gameTime
                            + (long) i * STEP_DELAY_TICKS;

            int indexFromEnd =
                    (ringCount - 1) - i;

            long removalTime =
                    retreatStartTime
                            + (long) indexFromEnd * RETREAT_STEP_DELAY_TICKS;

            for (BlockPos pos : rawRings.get(i)) {

                blocks.add(
                        new WaveBlock(
                                pos,
                                fluidLevel,
                                placementTime,
                                removalTime
                        )
                );

                boxMinX = Math.min(boxMinX, pos.getX());
                boxMaxX = Math.max(boxMaxX, pos.getX());
                boxMinZ = Math.min(boxMinZ, pos.getZ());
                boxMaxZ = Math.max(boxMaxZ, pos.getZ());
            }
        }

        long endTime =
                retreatStartTime
                        + (long) (ringCount - 1) * RETREAT_STEP_DELAY_TICKS;

        LOGGER.info(
                "[ShorelineWave] wave {} created at {}: rings={}, "
                        + "gameTime={}, lastPlacementTime={}, "
                        + "retreatStartTime={}, endTime={}",
                waveId,
                startAbove,
                ringCount,
                gameTime,
                lastPlacementTime,
                retreatStartTime,
                endTime
        );

        return new Wave(
                waveId,
                level,
                blocks,
                endTime,
                boxMinX,
                boxMaxX,
                boxMinZ,
                boxMaxZ,
                startAbove.getY()
        );
    }


    private ShoreDirection findShoreDirection(
            ServerLevel level,
            BlockPos waterPos
    ) {

        BlockPos.MutableBlockPos pos =
                new BlockPos.MutableBlockPos();

        for (int dx = -1;
             dx <= 1;
             dx++) {

            for (int dz = -1;
                 dz <= 1;
                 dz++) {

                if (dx == 0 && dz == 0) {
                    continue;
                }

                pos.set(
                        waterPos.getX() + dx,
                        waterPos.getY(),
                        waterPos.getZ() + dz
                );

                if (isDryGround(
                        level,
                        pos
                )) {
                    return new ShoreDirection(dx, dz);
                }
            }
        }

        return null;
    }

    private boolean isDryGround(
            ServerLevel level,
            BlockPos pos
    ) {

        BlockState state =
                level.getBlockState(pos);

        return (
                state.is(Blocks.SAND)
                        || state.is(Blocks.GRASS_BLOCK)
        )
                && level.getBlockState(
                pos.above()
        ).isAir();
    }


    private static long packXZ(
            int x,
            int z
    ) {

        return ((long) x << 32)
                ^ (z & 0xFFFFFFFFL);
    }

    private static long cellHash(
            int cellX,
            int cellZ,
            long seed
    ) {

        long h = seed;

        h = h
                * 6364136223846793005L
                + cellX
                * 1442695040888963407L
                + 0x51ED270B4A2C1D3FL;

        h = h
                * 6364136223846793005L
                + cellZ
                * 1442695040888963407L
                + 0x2A9D3B7C6E1F0854L;

        h ^= h >>> 33;

        h *= 0xFF51AFD7ED558CCDL;

        h ^= h >>> 33;

        return h;
    }
}