package org.example.aeroworld.worldgen.biome;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

public enum BiomeOverlay {
    WATER,
    PLATEAU,
    PEAKS,
    RIDGES,
    RIVERS;

    public record Inputs(double cont, double eros, double ridge, double plateau, boolean deepLake) {}

    public interface Real {
        double cont();
        double eros();
        double ridge();
        double plateau();
        boolean deepLake();
        boolean river();
    }

    public static final String DEFAULT = "water,plateau,rivers";

    public static Set<BiomeOverlay> fromProperty(String value, Consumer<String> warn) {
        return parse(value == null ? DEFAULT : value, warn);
    }

    public static Set<BiomeOverlay> parse(String value, Consumer<String> warn) {
        EnumSet<BiomeOverlay> out = EnumSet.noneOf(BiomeOverlay.class);
        if (value != null) {
            for (String raw : value.split(",")) {
                String s = raw.trim();
                if (s.isEmpty()) continue;
                if (s.equalsIgnoreCase("none")) return Collections.unmodifiableSet(EnumSet.noneOf(BiomeOverlay.class));
                try {
                    out.add(valueOf(s.toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    warn.accept("aeroworld.biomeOverlay: неизвестный слой '" + s + "', игнорирую");
                }
            }
        }
        return Collections.unmodifiableSet(out);
    }

    public static Inputs select(Set<BiomeOverlay> overlay, Real real, Inputs field) {
        if (overlay == null) {
            return new Inputs(real.cont(), real.eros(), real.ridge(), real.plateau(), real.deepLake());
        }
        boolean water = overlay.contains(WATER);
        return new Inputs(
                water ? real.cont() : field.cont(),
                overlay.contains(PEAKS) ? real.eros() : field.eros(),
                overlay.contains(RIDGES) ? real.ridge() : field.ridge(),
                field.plateau(),
                water && real.deepLake());
    }

    public static final Set<String> LAND_BIOMES = Set.of("frozen_peaks", "jagged_peaks", "stony_peaks",
            "windswept_hills", "alpine_meadow", "karst_highlands", "volcanic_wastes", "ashen_plateau");

    public static Set<String> parseLand(String value, Consumer<String> warn) {
        Set<String> out = new java.util.HashSet<>();
        if (value != null) {
            for (String raw : value.split(",")) {
                String n = raw.trim().toLowerCase(Locale.ROOT);
                if (n.startsWith("aeroworld:")) n = n.substring(10);
                if (n.isEmpty() || n.equals("none")) continue;
                if (LAND_BIOMES.contains(n)) out.add(n);
                else warn.accept("aeroworld.biomeLand: неизвестный биом '" + raw.trim() + "', игнорирую");
            }
        }
        return Collections.unmodifiableSet(out);
    }

    public static String resolveWithLand(Set<BiomeOverlay> overlay, Set<String> land, Real real, Inputs field,
                                         java.util.function.Function<Inputs, String> resolve) {
        String legacy = resolve.apply(select(overlay, real, field));
        boolean plateau = overlay != null && overlay.contains(PLATEAU);
        if (overlay == null || (land.isEmpty() && !plateau)) return legacy;
        String full = resolve.apply(select(null, real, field));
        return land.contains(full) || (plateau && full.equals("ashen_plateau")) ? full : legacy;
    }

    public static String withRiver(Set<BiomeOverlay> overlay, Real real, String biome, double temp) {
        if (overlay == null || !overlay.contains(RIVERS) || biome.equals("deep_lake")
                || real.cont() < 0.0 || !real.river()) return biome;
        return temp < -0.3 ? "frozen_river" : "river";
    }

    public static String compareSources(String field, String copy) {
        if (field.equals(copy)) return "";
        String kf = kind(field), kc = kind(copy);
        if (!kf.equals(kc)) return "MISMATCH";
        return kf.equals("ocean") ? "variant differs" : "";
    }

    private static String kind(String name) {
        return name.equals("deep_lake") ? "lake" : name.contains("ocean") ? "ocean" : "land";
    }
}
