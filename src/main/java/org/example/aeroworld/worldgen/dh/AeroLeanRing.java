package org.example.aeroworld.worldgen.dh;

import net.minecraft.world.level.LevelHeightAccessor;

public final class AeroLeanRing {

    public static final boolean ENABLED = Boolean.getBoolean("aeroworld.dhLeanRing");

    private static final ThreadLocal<long[]> STATE = ThreadLocal.withInitial(() -> new long[AeroGenStageStats.STAGES + 1]);

    private AeroLeanRing() { }

    public static void begin(int stage) {
        long[] s = STATE.get();
        s[stage] = AeroGenStageStats.start();
        if (stage == AeroGenStageStats.RING) s[AeroGenStageStats.STAGES] = 1;
    }

    public static void end(int stage) {
        long[] s = STATE.get();
        if (stage == AeroGenStageStats.RING) s[AeroGenStageStats.STAGES] = 0;
        AeroGenStageStats.end(stage, s[stage]);
    }

    public static void reset() {
        STATE.get()[AeroGenStageStats.STAGES] = 0;
    }

    public static LevelHeightAccessor height(LevelHeightAccessor level) {
        return ENABLED && STATE.get()[AeroGenStageStats.STAGES] == 1 ? new Height(level.getMinBuildHeight()) : level;
    }

    private record Height(int minY) implements LevelHeightAccessor {
        @Override public int getHeight() { return 16; }
        @Override public int getMinBuildHeight() { return minY; }
    }
}
