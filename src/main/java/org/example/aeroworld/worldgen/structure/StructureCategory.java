package org.example.aeroworld.worldgen.structure;

public enum StructureCategory {

    SURFACE,
    ISLAND,
    UNDERGROUND,
    WATER,
    SKY_FLOATING,
    DENY;

    public boolean requiresSolidGround() {
        return this == SURFACE || this == ISLAND;
    }

    public boolean requiresLayerBoundsCheck() {
        return this == ISLAND || this == SKY_FLOATING;
    }
}
