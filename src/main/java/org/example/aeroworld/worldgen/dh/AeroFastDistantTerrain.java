package org.example.aeroworld.worldgen.dh;

import org.example.aeroworld.config.DhOverrideSettings;

public class AeroFastDistantTerrain {

    private static volatile boolean ENABLED = true;

    public static void setEnabled(boolean enabled) { ENABLED = enabled; }
    public static boolean isEnabled() { return ENABLED; }

    private final int layer2Threshold;
    private final int layer3Threshold;
    private final int layer4Threshold;

    public AeroFastDistantTerrain(DhOverrideSettings settings) {
        this.layer2Threshold = settings != null ? settings.layer2DetailThreshold() : 7;
        this.layer3Threshold = settings != null ? settings.layer3DetailThreshold() : 6;
        this.layer4Threshold = settings != null ? settings.layer4DetailThreshold() : 6;
    }

    public static int subsamplesForDetailLevel(byte detailLevel) {
        return switch (detailLevel) {
            case 1 -> 6;
            case 2 -> 5;
            case 3 -> 4;
            default -> 3;
        };
    }

    public boolean isLayer2Coarse(byte detailLevel) {
        return ENABLED && detailLevel >= layer2Threshold;
    }

    public boolean isLayer3Coarse(byte detailLevel) {
        return ENABLED && detailLevel >= layer3Threshold;
    }

    public boolean isLayer4Coarse(byte detailLevel) {
        return ENABLED && detailLevel >= layer4Threshold;
    }

    public int getLayer2Threshold() { return layer2Threshold; }
    public int getLayer3Threshold() { return layer3Threshold; }
    public int getLayer4Threshold() { return layer4Threshold; }
}