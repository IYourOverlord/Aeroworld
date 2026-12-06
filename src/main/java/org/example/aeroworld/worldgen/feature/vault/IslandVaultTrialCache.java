package org.example.aeroworld.worldgen.feature.vault;

import net.minecraft.core.BlockPos;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public final class IslandVaultTrialCache {

    private final ConcurrentHashMap<Long, Progress> map = new ConcurrentHashMap<>();

    private static long key(int layerId, int cx, int cz) {
        long h = ((long) layerId) * 0x9E3779B97F4A7C15L
                ^ ((long) cx * 341873128712L)
                ^ ((long) cz * 132897987541L);
        h = h ^ (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h = h ^ (h >>> 33);
        h *= 0xC4CEB9FE1A85EC53L;
        return h ^ (h >>> 33);
    }

    public Progress getOrCreate(int layerId, int cx, int cz, int vaultCount, int trialSpawnerCount) {
        return map.computeIfAbsent(key(layerId, cx, cz), k -> new Progress(vaultCount, trialSpawnerCount));
    }

    public Progress getOrCreate(int layerId, int cx, int cz, int vaultCount, int trialSpawnerCount,
                                java.util.function.Consumer<Boolean> wasCreatedCallback) {
        long k = key(layerId, cx, cz);
        boolean[] created = {false};
        Progress p = map.computeIfAbsent(k, kk -> { created[0] = true; return new Progress(vaultCount, trialSpawnerCount); });
        if (wasCreatedCallback != null) wasCreatedCallback.accept(created[0]);
        return p;
    }

    public void release(int layerId, int cx, int cz) {
        map.remove(key(layerId, cx, cz));
    }

    public int size() {
        return map.size();
    }

    public static final class Progress {
        public final AtomicInteger vaultsRemaining;
        public final AtomicInteger trialSpawnersRemaining;
        public final List<BlockPos> placed = new CopyOnWriteArrayList<>();

        private Progress(int vaultCount, int trialSpawnerCount) {
            this.vaultsRemaining = new AtomicInteger(vaultCount);
            this.trialSpawnersRemaining = new AtomicInteger(trialSpawnerCount);
        }

        public boolean isComplete() {
            return vaultsRemaining.get() <= 0 && trialSpawnersRemaining.get() <= 0;
        }

        public List<BlockPos> placedView() {
            return Collections.unmodifiableList(placed);
        }
    }
}