package org.example.aeroworld.worldgen.dh;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicLongArray;

public final class AeroGenStageStats {

    public static final boolean ENABLED = Boolean.getBoolean("aeroworld.dhPoolStats");

    public static final int BIOMES = 0, STRUCTS = 1, NOISE = 2, SURFACE = 3, VANILLA = 4, CLEANUP = 5, ORE = 6, TAIL = 7, RING = 8,
            LIGHT = 9, HMAP = 10, DIRECT = 11, BATCH = 12, LODBUILD = 13;
    private static final String[] NAME = {"biomes", "structs", "noise", "surface", "vanilla", "cleanup", "ore", "tail", "ring",
            "light", "hmap", "direct", "batch", "lodbuild"};
    public static final int STAGES = NAME.length;
    private static boolean wraps(int stage) { return stage == DIRECT || stage == BATCH; }

    private static final AtomicLongArray COUNT = new AtomicLongArray(NAME.length);
    private static final AtomicLongArray NS = new AtomicLongArray(NAME.length);

    private AeroGenStageStats() { }

    public static long start() {
        return ENABLED ? System.nanoTime() : 0L;
    }

    public static void end(int stage, long startNs) {
        if (ENABLED) record(stage, System.nanoTime() - startNs);
    }

    public static long lap(int stage, long startNs) {
        if (!ENABLED) return 0L;
        long now = System.nanoTime();
        record(stage, now - startNs);
        return now;
    }

    static void record(int stage, long ns) {
        COUNT.incrementAndGet(stage);
        NS.addAndGet(stage, ns);
    }

    private static final long MIN_DRAIN_GAP_MS = 5000L;
    private static long lastDrainMs = 0L;

    public static String drain(double elapsedSec) {
        return drain(elapsedSec, System.currentTimeMillis());
    }

    static synchronized String drain(double elapsedSec, long nowMs) {
        if (nowMs - lastDrainMs < MIN_DRAIN_GAP_MS) return null;
        lastDrainMs = nowMs;
        long total = 0;
        long[] n = new long[NAME.length], ns = new long[NAME.length];
        long any = 0;
        for (int i = 0; i < NAME.length; i++) {
            n[i] = COUNT.getAndSet(i, 0);
            ns[i] = NS.getAndSet(i, 0);
            any += ns[i];
            if (!wraps(i)) total += ns[i];
        }
        if (any == 0) return null;
        double sec = Math.max(elapsedSec, 1e-9);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < NAME.length; i++) {
            if (n[i] == 0) continue;
            if (sb.length() > 0) sb.append(" | ");
            sb.append(String.format(Locale.ROOT, "%s n=%d (%.1f/s) threads=%.2f avg %.2f ms %s",
                    NAME[i], n[i], n[i] / sec, ns[i] / 1e9 / sec, ns[i] / 1e6 / n[i],
                    wraps(i) ? "wraps" : String.format(Locale.ROOT, "share %.0f%%", 100.0 * ns[i] / total)));
        }
        return sb.toString();
    }
}
