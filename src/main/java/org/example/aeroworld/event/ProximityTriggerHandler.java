package org.example.aeroworld.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.exampl.physical_structures.api.PhysicalStructures;
import org.exampl.physical_structures.api.PhysicalStructurePlacer.PlaceResult;
import org.exampl.physical_structures.api.provider.StructureSourceProviderRegistry;
import org.example.aeroworld.AeroWorld;
import org.example.aeroworld.command.GenOptState;
import org.example.aeroworld.structure.PendingStructureData;
import org.example.aeroworld.structure.StructurePlacementHelper;
import org.example.aeroworld.structure.StructureSizeCache;

import java.util.ArrayList;
import java.util.List;

public final class ProximityTriggerHandler {


    private static final int    CHECK_INTERVAL         = 20;

    private static final double TRIGGER_DISTANCE_XZ    = 96.0;
    private static final double TRIGGER_DISTANCE_XZ_SQ = TRIGGER_DISTANCE_XZ * TRIGGER_DISTANCE_XZ;

    private static final double TRIGGER_DISTANCE_Y     = 128.0;

    private static final int LAYER2_SURFACE_MIN = 390;
    private static final int LAYER2_SURFACE_MAX = 510;

    private static final int LAYER3_SURFACE_MIN = 990;
    private static final int LAYER3_SURFACE_MAX = 1150;

    private static final int MAX_ATTEMPTS_LOG = PendingStructureData.Entry.MAX_ATTEMPTS;


    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        if (!level.dimensionTypeRegistration().unwrapKey()
                .map(k -> k.location().getNamespace().equals(AeroWorld.MOD_ID))
                .orElse(false)) return;

        if (AeroWorld.structureScheduler != null) {
            AeroWorld.structureScheduler.flushToPersistence(level);
        }

        if (GenOptState.active) return;

        if (level.getGameTime() % CHECK_INTERVAL != 0) return;

        PendingStructureData data = PendingStructureData.getOrCreate(level);
        if (data.isEmpty()) return;

        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;

        long currentTick = level.getGameTime();

        List<PendingStructureData.Entry> nearby = new ArrayList<>();
        for (PendingStructureData.Entry entry : data.getAll()) {
            if (!entry.isReadyToRetry(currentTick)) continue;

            BlockPos pos = entry.pos();
            for (ServerPlayer player : players) {
                double dxA = player.getX() - pos.getX();
                double dzA = player.getZ() - pos.getZ();
                double dyA = player.getY();
                boolean inXZ = dxA * dxA + dzA * dzA <= TRIGGER_DISTANCE_XZ_SQ;
                if (!inXZ) continue;
                boolean nearLayer2 = dyA >= LAYER2_SURFACE_MIN - TRIGGER_DISTANCE_Y
                        && dyA <= LAYER2_SURFACE_MAX + TRIGGER_DISTANCE_Y;
                boolean nearLayer3 = dyA >= LAYER3_SURFACE_MIN - TRIGGER_DISTANCE_Y
                        && dyA <= LAYER3_SURFACE_MAX + TRIGGER_DISTANCE_Y;
                if (nearLayer2 || nearLayer3) {
                    nearby.add(entry);
                    break;
                }
            }
        }

        for (PendingStructureData.Entry entry : nearby) {
            tryPlace(level, entry, data, currentTick);
        }
    }


    public int forcePlaceAll(ServerLevel level) {
        if (AeroWorld.structureScheduler != null) {
            AeroWorld.structureScheduler.flushToPersistence(level);
        }

        PendingStructureData data = PendingStructureData.getOrCreate(level);
        long currentTick = level.getGameTime();

        List<PendingStructureData.Entry> snapshot = new ArrayList<>(data.getAll());

        int successCount = 0;
        int total = snapshot.size();
        int processed = 0;
        for (PendingStructureData.Entry entry : snapshot) {
            processed++;
            if (entry.isExhausted()) {
                continue;
            }

            int centerCX = entry.pos().getX() >> 4;
            int centerCZ = entry.pos().getZ() >> 4;
            for (int dcx = -2; dcx <= 2; dcx++) {
                for (int dcz = -2; dcz <= 2; dcz++) {
                    level.getChunk(centerCX + dcx, centerCZ + dcz,
                            net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
                }
            }

            int before = data.getAll().size();
            tryPlace(level, entry, data, currentTick);
            boolean stillPending = data.getAll().stream().anyMatch(e ->
                    e.id().equals(entry.id()) && e.pos().getX() == entry.pos().getX() && e.pos().getZ() == entry.pos().getZ());
            if (!stillPending) {
                successCount++;
            }

            if (processed % 200 == 0) {
            }
        }

        return successCount;
    }


    private void tryPlace(ServerLevel level,
                          PendingStructureData.Entry entry,
                          PendingStructureData data,
                          long currentTick) {

        int x  = entry.pos().getX();
        int z  = entry.pos().getZ();
        ResourceLocation id = entry.id();

        if (entry.isExhausted()) {
            data.remove(entry);
            return;
        }

        int surfaceY = findRealSurface(level, x, z);
        if (surfaceY < 0) {
            data.replaceEntry(entry, entry.withNextRetry(currentTick));
            return;
        }

        BlockPos origin = new BlockPos(x, surfaceY + 1, z);

        boolean isExcraft = "excraft".equals(id.getNamespace());
        Vec3i structureSize = isExcraft ? null : StructureSizeCache.getSize(level, toNbtLocation(id));

        if (structureSize != null) {
            if (!StructurePlacementHelper.areChunksReady(level, origin, structureSize)) {
                data.replaceEntry(entry, entry.withNextRetry(currentTick));
                return;
            }

            if (entry.attempts() >= 2
                    && !StructurePlacementHelper.isSpaceClear(level, origin, structureSize)) {
                data.replaceEntry(entry, entry.withNextRetry(currentTick));
                return;
            }
        } else {
            Vec3i fallbackSize = new Vec3i(16, 10, 16);
            if (!StructurePlacementHelper.areChunksReady(level, origin, fallbackSize)) {
                data.replaceEntry(entry, entry.withNextRetry(currentTick));
                return;
            }

            if (entry.attempts() >= 2
                    && !StructurePlacementHelper.isSpaceClear(level, origin, fallbackSize)) {
                data.replaceEntry(entry, entry.withNextRetry(currentTick));
                return;
            }
        }

        if (isExcraft) {
            boolean ok = StructureSourceProviderRegistry.place(level, origin, id, null);
            if (ok) {
                data.remove(entry);
            } else {
                data.replaceEntry(entry, entry.withNextRetry(currentTick));
            }
            return;
        }

        ResourceLocation defId = toDefinitionId(id);
        PlaceResult result = PhysicalStructures.spawnStructureResult(level, origin, defId);

        switch (result) {
            case SUCCESS -> {
                data.remove(entry);
            }
            case UNKNOWN_ID -> {
                data.remove(entry);
            }
            case LOAD_FAILED -> {
                data.replaceEntry(entry, entry.withNextRetry(currentTick));
            }
        }
    }


    private int findRealSurface(ServerLevel level, int x, int z) {
        int hmY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (hmY > LAYER3_SURFACE_MIN && hmY <= LAYER3_SURFACE_MAX) {
            return hmY - 1;
        }
        if (hmY > LAYER2_SURFACE_MIN && hmY <= LAYER2_SURFACE_MAX) {
            return hmY - 1;
        }

        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = LAYER3_SURFACE_MAX; y >= LAYER3_SURFACE_MIN; y--) {
            p.set(x, y, z);
            if (!level.getBlockState(p).isAir()
                    && level.getBlockState(p.above()).isAir()) {
                return y;
            }
        }

        for (int y = LAYER2_SURFACE_MAX; y >= LAYER2_SURFACE_MIN; y--) {
            p.set(x, y, z);
            if (!level.getBlockState(p).isAir()
                    && level.getBlockState(p.above()).isAir()) {
                return y;
            }
        }

        return -1;
    }


    private static ResourceLocation toNbtLocation(ResourceLocation id) {
        String path = id.getPath();
        if (path.endsWith(".nbt")) {

            if (!path.contains("/")) {
                path = "structures/" + path;
            }
            return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), path);
        }
        return ResourceLocation.fromNamespaceAndPath(
                id.getNamespace(), "structures/" + path + ".nbt");
    }

    private static ResourceLocation toDefinitionId(ResourceLocation id) {
        String path = id.getPath();
        if (path.contains("/")) {
            path = path.substring(path.lastIndexOf('/') + 1);
        }
        if (path.endsWith(".nbt")) {
            path = path.substring(0, path.length() - 4);
        }
        return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), path);
    }
}