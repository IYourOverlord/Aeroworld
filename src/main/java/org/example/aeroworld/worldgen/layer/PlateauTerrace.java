package org.example.aeroworld.worldgen.layer;

import org.example.aeroworld.worldgen.noise.AeroNoise;

public final class PlateauTerrace {

    public static final double RISE = 30.0;
    public static final double DEPTH = 60.0;
    public static final double FLOOR_Y = 8.0;
    public static final double STEP = 6.0;
    public static final double PLATFORM = 0.9;
    public static final double NOISE_FREQ = 0.00015;
    public static final double NOISE_LO = 0.12, NOISE_HI = 0.15;
    public static final double CANYON_FREQ = 0.0012;
    public static final double CANYON_W0 = 0.008, CANYON_W1 = 0.09;
    public static final double CANYON_MASK_LO = 0.85, CANYON_MASK_HI = 1.0;
    public static final double GULLY_FREQ = 0.0045, GULLY_W0 = 0.012, GULLY_W1 = 0.05, GULLY_DEPTH = 0.35;
    public static final double PILLAR_FREQ = 0.02, PILLAR_LO = 0.40, PILLAR_HI = 0.65, PILLAR_H = 32.0;
    public static final double BRIDGE_FREQ = 0.003, BRIDGE_W0 = 0.012, BRIDGE_W1 = 0.03;
    public static final int BRIDGE_EPS = 2;
    public static final double BRIDGE_COS_LO = 0.35, BRIDGE_COS_HI = 0.65, BRIDGE_MIN_GRAD = 0.0015;
    public static final double BRIDGE_GATE_FREQ = 0.0009, BRIDGE_GATE_MIN = 0.1;
    public static final double BRIDGE_VOID_MIN = 0.5;
    public static final int DECK = 4, CLEARANCE = 3;
    public static final double JITTER_FREQ = 0.004, JITTER = 3.0;
    public static final double BIOME_MASK_MIN = 0.5;
    public static final double BIOME_CONT_MIN = 0.10, BIOME_RIDGE_MAX = 0.3;

    private PlateauTerrace() {}

    public static double smoothstep(double edge0, double edge1, double value) {
        double t = Math.max(0.0, Math.min(1.0, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }

    public static double gate(double continentality, double ridge) {
        return smoothstep(0.04, 0.22, continentality) * (1.0 - ridge);
    }

    public static double mask(double noise, double continentality, double ridge) {
        return smoothstep(NOISE_LO, NOISE_HI, noise) * gate(continentality, ridge);
    }

    private static double band(double n, double w0, double w1) {
        return 1.0 - smoothstep(w0, w1, Math.abs(n));
    }

    private static double inner(double mask) {
        return smoothstep(CANYON_MASK_LO, CANYON_MASK_HI, mask);
    }

    public static double core(double canyonNoise, double mask) {
        return band(canyonNoise, CANYON_W0, CANYON_W1) * inner(mask);
    }

    public static double gully(double gullyNoise, double mask) {
        return GULLY_DEPTH * band(gullyNoise, GULLY_W0, GULLY_W1) * inner(mask);
    }

    public static double pillar(double pillarNoise, double mask) {
        return smoothstep(PILLAR_LO, PILLAR_HI, pillarNoise) * inner(mask);
    }

    public static double bridge(double bridgeNoise, double gateNoise) {
        return band(bridgeNoise, BRIDGE_W0, BRIDGE_W1) * smoothstep(BRIDGE_GATE_MIN - 0.05, BRIDGE_GATE_MIN + 0.05, gateNoise);
    }

    public static double canyonNoise(AeroNoise n, int wx, int wz) {
        return n.fbm2D(wx * CANYON_FREQ + 7919.0, wz * CANYON_FREQ - 7919.0, 2, 2.0, 0.5);
    }

    private static double bridgeNoise(AeroNoise n, int wx, int wz) {
        return n.noise2D(wx * BRIDGE_FREQ - 2293.0, wz * BRIDGE_FREQ + 6101.0);
    }

    public static double bridgeAt(AeroNoise n, int wx, int wz) {
        double bn = bridgeNoise(n, wx, wz);
        double b = bridge(bn, n.noise2D(wx * BRIDGE_GATE_FREQ + 5003.0, wz * BRIDGE_GATE_FREQ - 1307.0));
        if (b <= 0.0) return 0.0;
        double cn = canyonNoise(n, wx, wz);
        double bx = bridgeNoise(n, wx + BRIDGE_EPS, wz) - bn, bz = bridgeNoise(n, wx, wz + BRIDGE_EPS) - bn;
        double cx = canyonNoise(n, wx + BRIDGE_EPS, wz) - cn, cz = canyonNoise(n, wx, wz + BRIDGE_EPS) - cn;
        double bl = Math.hypot(bx, bz), cl = Math.hypot(cx, cz);
        if (cl < 1e-9) return 0.0;
        double cos = Math.abs(bx * cx + bz * cz) / (bl * cl);
        return b * (1.0 - smoothstep(BRIDGE_COS_LO, BRIDGE_COS_HI, cos))
                * smoothstep(BRIDGE_MIN_GRAD * BRIDGE_EPS, 2.0 * BRIDGE_MIN_GRAD * BRIDGE_EPS, bl);
    }

    public static double column(AeroNoise n, double height, int wx, int wz, double mask, boolean bridges) {
        if (mask <= 0.0) return height;
        double jitter = n.noise2D(wx * JITTER_FREQ, wz * JITTER_FREQ) * JITTER;
        double core = 0.0, pillar = 0.0;
        if (mask > CANYON_MASK_LO) {
            core = core(canyonNoise(n, wx, wz), mask);
            if (bridges && core > 0.0) core *= 1.0 - bridgeAt(n, wx, wz);
            core = Math.max(core, gully(n.fbm2D(wx * GULLY_FREQ + 3571.0, wz * GULLY_FREQ + 1237.0, 2, 2.0, 0.5), mask));
            pillar = pillar(n.noise2D(wx * PILLAR_FREQ + 911.0, wz * PILLAR_FREQ + 4177.0), mask);
        }
        return apply(height, mask, core, jitter, pillar);
    }

    public static boolean hasBridgeVoid(double bridge, int floorY, int surfaceY) {
        return bridge >= BRIDGE_VOID_MIN && floorY + CLEARANCE <= surfaceY - DECK;
    }

    public static double terrace(double h, double step) {
        double t = h / step;
        double fl = Math.floor(t);
        return step * (fl + smoothstep(PLATFORM, 1.0, t - fl));
    }

    public static double apply(double height, double mask) {
        return apply(height, mask, 0.0, 0.0);
    }

    public static double apply(double height, double mask, double core, double jitter) {
        return apply(height, mask, core, jitter, 0.0);
    }

    public static double apply(double height, double mask, double core, double jitter, double pillar) {
        if (mask <= 0.0) return height;
        double lowered = Math.max(height + RISE * mask - DEPTH * core, Math.min(height, FLOOR_Y)) + PILLAR_H * pillar * mask;
        double shift = jitter * mask;
        return height + (terrace(lowered + shift, STEP) - shift - height) * mask;
    }

    public static boolean isPlateauBiome(double mask, double continentality, double ridge, double temp) {
        return mask > BIOME_MASK_MIN && continentality >= BIOME_CONT_MIN
                && ridge < BIOME_RIDGE_MAX && temp >= 0.0;
    }
}
