package org.example.aeroworld.worldgen.dh;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class AeroCascadeLeaf {

    public static final int RADIUS = Math.max(0, Integer.getInteger("aeroworld.dhCascadeLeafRadius", 0));
    static final int LEAF_PARENT_DETAIL = 7;

    private static final AtomicLong SKIPPED = new AtomicLong();
    private static final AtomicBoolean LOGGED = new AtomicBoolean();
    private static volatile int targetX, targetZ;
    private static final Set<Long> SKIPPED_POS = new HashSet<>();
    private static final AtomicLong REARMED = new AtomicLong();
    private static boolean rearmPending;
    private static int lastRearmX = Integer.MIN_VALUE, lastRearmZ;

    private AeroCascadeLeaf() { }

    public static void setTarget(int x, int z) {
        targetX = x;
        targetZ = z;
    }

    public static boolean skip(int detail, int minCornerX, int minCornerZ, int widthBlocks) {
        boolean s = isFar(detail, minCornerX, minCornerZ, widthBlocks);
        if (s) SKIPPED.incrementAndGet();
        return s;
    }

    public static boolean isFar(int detail, int minCornerX, int minCornerZ, int widthBlocks) {
        return shouldSkip(RADIUS, detail, minCornerX, minCornerZ, widthBlocks, targetX, targetZ);
    }

    public static void remember(long pos) {
        SKIPPED_POS.add(pos);
    }

    public static Iterator<Long> skippedIterator() {
        return SKIPPED_POS.iterator();
    }

    public static boolean rearmDue(int px, int pz) {
        if (RADIUS <= 0 || SKIPPED_POS.isEmpty()) return false;
        if (!rearmPending && (lastRearmX == Integer.MIN_VALUE
                || Math.max(Math.abs((long) px - lastRearmX), Math.abs((long) pz - lastRearmZ)) >= RADIUS / 4)) {
            rearmPending = true;
            lastRearmX = px;
            lastRearmZ = pz;
        }
        return rearmPending;
    }

    public static void rearmDone(int n, int cap) {
        REARMED.addAndGet(n);
        if (n < cap) rearmPending = false;
    }

    public static long drainRearmed() {
        return REARMED.getAndSet(0);
    }

    static boolean shouldSkip(int radius, int detail, int minCornerX, int minCornerZ, int widthBlocks, int px, int pz) {
        if (radius <= 0 || detail != LEAF_PARENT_DETAIL) return false;
        int half = widthBlocks / 2;
        long dx = Math.abs((long) minCornerX + half - px) - half;
        long dz = Math.abs((long) minCornerZ + half - pz) - half;
        return Math.max(dx, dz) > radius;
    }

    public static boolean firstUse() {
        return LOGGED.compareAndSet(false, true);
    }

    public static long drainSkipped() {
        return SKIPPED.getAndSet(0);
    }
}
