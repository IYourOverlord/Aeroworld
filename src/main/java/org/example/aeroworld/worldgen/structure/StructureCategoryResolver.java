package org.example.aeroworld.worldgen.structure;

import net.minecraft.resources.ResourceLocation;
import org.example.aeroworld.worldgen.layer.HighIslandGenerator;
import org.example.aeroworld.worldgen.layer.Layer1FlatGenerator;
import org.example.aeroworld.worldgen.layer.LowerIslandGenerator;
import org.example.aeroworld.worldgen.layer.UpperIslandGenerator;

import java.util.Locale;
import java.util.Set;

public final class StructureCategoryResolver {

    private static final Set<ResourceLocation> DENIED = Set.of(
            ResourceLocation.parse("minecraft:nether_fossil")
    );

    private static final Set<ResourceLocation> ALWAYS_ALLOW = Set.of();

    private static final Set<String> UNDERGROUND_TOKENS = Set.of(
            "mineshaft", "trial_chambers", "ancient_city", "stronghold",
            "underground", "cave", "dungeon"
    );

    private static final Set<String> WATER_TOKENS = Set.of(
            "ocean", "monument", "shipwreck", "ruins", "underwater", "buried_treasure"
    );

    private static final Set<String> SKY_FLOATING_TOKENS = Set.of(
            "sky", "airship", "floating", "aerial", "cloud", "flying"
    );

    private static final Set<ResourceLocation> KNOWN_UNDERGROUND = Set.of(
            ResourceLocation.parse("minecraft:mineshaft"),
            ResourceLocation.parse("minecraft:trial_chambers"),
            ResourceLocation.parse("minecraft:ancient_city"),
            ResourceLocation.parse("minecraft:stronghold"),
            ResourceLocation.parse("minecraft:fortress"),
            ResourceLocation.parse("minecraft:bastion_remnant")
    );

    private static final Set<ResourceLocation> KNOWN_SKY_FLOATING = Set.of(
            ResourceLocation.parse("minecraft:end_city")
    );

    private StructureCategoryResolver() {}

    public static StructureCategory resolve(ResourceLocation structureId) {
        if (structureId == null) return StructureCategory.SURFACE;
        if (DENIED.contains(structureId)) return StructureCategory.DENY;
        if (KNOWN_SKY_FLOATING.contains(structureId)) return StructureCategory.SKY_FLOATING;
        if (ALWAYS_ALLOW.contains(structureId)) return StructureCategory.SURFACE;
        if (KNOWN_UNDERGROUND.contains(structureId)) return StructureCategory.UNDERGROUND;

        String path = structureId.getPath().toLowerCase(Locale.ROOT);

        for (String token : UNDERGROUND_TOKENS) {
            if (path.contains(token)) return StructureCategory.UNDERGROUND;
        }
        for (String token : WATER_TOKENS) {
            if (path.contains(token)) return StructureCategory.WATER;
        }
        for (String token : SKY_FLOATING_TOKENS) {
            if (path.contains(token)) return StructureCategory.SKY_FLOATING;
        }

        return StructureCategory.SURFACE;
    }

    @Deprecated
    public static StructureCategory resolveForY(ResourceLocation structureId, int baseY) {
        StructureCategory base = resolve(structureId);

        if (base == StructureCategory.UNDERGROUND
                || base == StructureCategory.WATER
                || base == StructureCategory.DENY) {
            return base;
        }

        if (isIslandLayerY(baseY)) {
            if (base == StructureCategory.SKY_FLOATING) return StructureCategory.SKY_FLOATING;
            return StructureCategory.ISLAND;
        }

        return base;
    }

    public static StructureCategory resolveForActualLayer(ResourceLocation structureId, int actualLayer) {
        StructureCategory base = resolve(structureId);

        if (base == StructureCategory.UNDERGROUND
                || base == StructureCategory.WATER
                || base == StructureCategory.DENY) {
            return base;
        }

        if (base == StructureCategory.SKY_FLOATING) {
            return StructureCategory.SKY_FLOATING;
        }

        if (actualLayer == 2 || actualLayer == 3 || actualLayer == 4) {
            return StructureCategory.ISLAND;
        }
        if (actualLayer == 1) {
            return StructureCategory.SURFACE;
        }

        return StructureCategory.SURFACE;
    }

    private static final int LAYER_MARGIN = 20;

    public static boolean isIslandLayerY(int y) {
        return (y >= LowerIslandGenerator.LAYER_MIN_Y - LAYER_MARGIN
                && y <= LowerIslandGenerator.LAYER_MAX_Y + LAYER_MARGIN)
                || (y >= HighIslandGenerator.LAYER_MIN_Y - LAYER_MARGIN
                && y <= HighIslandGenerator.LAYER_MAX_Y + LAYER_MARGIN)
                || (y >= UpperIslandGenerator.LAYER_MIN_Y - LAYER_MARGIN
                && y <= UpperIslandGenerator.LAYER_MAX_Y + LAYER_MARGIN);
    }

    public static boolean isVoidGapY(int y) {
        return (y > Layer1FlatGenerator.LAYER_MAX_Y
                && y < LowerIslandGenerator.LAYER_MIN_Y - LAYER_MARGIN)
                || (y > LowerIslandGenerator.LAYER_MAX_Y + LAYER_MARGIN
                && y < HighIslandGenerator.LAYER_MIN_Y - LAYER_MARGIN)
                || (y > HighIslandGenerator.LAYER_MAX_Y + LAYER_MARGIN
                && y < UpperIslandGenerator.LAYER_MIN_Y - LAYER_MARGIN);
    }
}