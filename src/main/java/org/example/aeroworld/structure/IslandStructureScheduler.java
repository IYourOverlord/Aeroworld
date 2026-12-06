package org.example.aeroworld.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.example.aeroworld.AeroWorld;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public class IslandStructureScheduler {

    private final ConcurrentLinkedQueue<PendingStructureData.Entry> queue =
            new ConcurrentLinkedQueue<>();

    private final Set<Long> seenChunks = ConcurrentHashMap.newKeySet();


    public void enqueue(int islandBlockX, int islandBlockZ, ResourceLocation id) {
        long chunkKey = (long)(islandBlockX >> 4) & 0xFFFFFFFFL
                | ((long)(islandBlockZ >> 4) & 0xFFFFFFFFL) << 32;

        if (!seenChunks.add(chunkKey)) {
            return;
        }

        BlockPos pos = new BlockPos(islandBlockX, 0, islandBlockZ);
        queue.add(new PendingStructureData.Entry(pos, id));

    }


    public void flushToPersistence(ServerLevel level) {
        if (queue.isEmpty()) return;

        PendingStructureData data = PendingStructureData.getOrCreate(level);
        PendingStructureData.Entry entry;
        int count = 0;

        while ((entry = queue.poll()) != null) {
            data.addEntry(entry.pos(), entry.id());
            count++;
        }

        if (count > 0) {
        }
    }

    public void resetSeenChunks() {
        seenChunks.clear();
    }
}