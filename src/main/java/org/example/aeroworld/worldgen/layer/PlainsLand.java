package org.example.aeroworld.worldgen.layer;

import org.example.aeroworld.worldgen.noise.AeroNoise;

public final class PlainsLand {
    public static final double CONT = 0.45;
    public static final double EROSION = 0.40;
    public static final double BIOME_MASK = 0.60;
    public static final double HILL_LIFT = 5.0;
    public static final double HILL_AMP = 6.0;

    private static final double FREQ = 0.00035;
    private static final double LO = 0.06;
    private static final double HI = 0.18;
    private static final double WHEAT_FREQ = 0.0009;
    private static final double WHEAT_MIN = 0.03;

    private PlainsLand() {}

    public static double mask(AeroNoise n, double wx, double wz) {
        return PlateauTerrace.smoothstep(LO, HI, n.fbm2D(wx * FREQ, wz * FREQ, 3, 2.0, 0.5));
    }

    public static boolean wheat(AeroNoise n, double wx, double wz) {
        return n.fbm2D(wx * WHEAT_FREQ, wz * WHEAT_FREQ, 2, 2.0, 0.5) > WHEAT_MIN;
    }

    public static double lift(double value, double target, double mask) {
        return value + mask * Math.max(0.0, target - value);
    }
}
