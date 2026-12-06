package org.example.aeroworld.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.example.aeroworld.AeroWorld;

public final class StructurePlacementHelper {

    private StructurePlacementHelper() {}


    public static Vec3i getStructureSize(ServerLevel level, ResourceLocation nbtLocation) {
        try {
            var resource = level.getServer()
                    .getResourceManager()
                    .getResourceOrThrow(nbtLocation);
            try (var stream = resource.open()) {
                CompoundTag nbt = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
                if (nbt.contains("size")) {
                    var list = nbt.getList("size", 3);
                    if (list.size() == 3) {
                        return new Vec3i(list.getInt(0), list.getInt(1), list.getInt(2));
                    }
                }
            }
        } catch (Exception e) {
        }
        return null;
    }


    public static boolean areChunksReady(ServerLevel level, BlockPos origin, Vec3i size) {
        int minCX = origin.getX() >> 4;
        int minCZ = origin.getZ() >> 4;
        int maxCX = (origin.getX() + Math.max(size.getX() - 1, 0)) >> 4;
        int maxCZ = (origin.getZ() + Math.max(size.getZ() - 1, 0)) >> 4;

        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) {
                    return false;
                }
            }
        }
        return true;
    }


    public static boolean isSpaceClear(ServerLevel level, BlockPos origin, Vec3i size) {
        final int STEP = 3;
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        for (int dx = 0; dx < size.getX(); dx += STEP) {
            for (int dy = 1; dy < size.getY(); dy += STEP) {
                for (int dz = 0; dz < size.getZ(); dz += STEP) {
                    mpos.set(origin.getX() + dx,
                             origin.getY() + dy,
                             origin.getZ() + dz);
                    if (!level.getBlockState(mpos).isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
