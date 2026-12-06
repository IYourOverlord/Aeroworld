package org.example.aeroworld.worldgen.layer;

import org.example.aeroworld.worldgen.noise.AeroNoise;

public class PlainsLandSelfCheck {
    public static void main(String[] args) {
        for (long seed : new long[]{1L, 12345L, 987654321L}) {
            AeroNoise plains = new AeroNoise(seed ^ 0x7B1D2E9FL);
            AeroNoise wheat = new AeroNoise(seed ^ 0x2C8E4A67L);
            int total = 0, land = 0, fields = 0;
            for (int i = -200; i < 200; i++) {
                for (int j = -200; j < 200; j++) {
                    double m = PlainsLand.mask(plains, i * 250.0, j * 250.0);
                    total++;
                    if (m < PlainsLand.BIOME_MASK) continue;
                    land++;
                    if (PlainsLand.wheat(wheat, i * 250.0, j * 250.0)) fields++;
                }
            }
            double landShare = (double) land / total, wheatShare = (double) fields / land;
            assert landShare > 0.12 && landShare < 0.35 : "plains share " + landShare;
            assert wheatShare > 0.30 && wheatShare < 0.70 : "wheat share " + wheatShare;
        }
        assert PlainsLand.lift(-0.9, PlainsLand.CONT, 0.0) == -0.9;
        assert PlainsLand.lift(0.9, PlainsLand.CONT, 1.0) == 0.9;
        assert Math.abs(PlainsLand.lift(-0.9, PlainsLand.CONT, 1.0) - PlainsLand.CONT) < 1e-9;
        assert PlainsLand.lift(-0.9, PlainsLand.EROSION, 1.0) >= PlainsLand.EROSION - 1e-9;
        System.out.println("PlainsLandSelfCheck ok");
    }
}
