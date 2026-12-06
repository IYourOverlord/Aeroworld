package org.example.aeroworld.structure;

import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.example.aeroworld.AeroWorld;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class StructureSizeCache {

    private static final Vec3i MISSING = new Vec3i(Integer.MIN_VALUE, 0, 0);

    private static final Map<ResourceLocation, Vec3i> CACHE = new ConcurrentHashMap<>();

    private StructureSizeCache() {}

    public static Vec3i getSize(ServerLevel level, ResourceLocation nbtLocation) {
        Vec3i cached = CACHE.get(nbtLocation);
        if (cached != null) {
            return cached == MISSING ? null : cached;
        }

        Vec3i size = StructurePlacementHelper.getStructureSize(level, nbtLocation);
        CACHE.put(nbtLocation, size != null ? size : MISSING);

        if (size != null) {
        } else {
        }

        return size;
    }

    public static void invalidate() {
        int size = CACHE.size();
        CACHE.clear();
    }
}
