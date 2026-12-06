package org.example.aeroworld.worldgen.structure;

public final class StructureSoleYSelfCheck {

    public static void main(String[] args) {
        assert StructureSupportValidator.medianOf(new int[] {0, 1, 0, -13, 1, 0, -9, 1, 0}) == 0;
        int[] in = {5, 1, 3};
        assert StructureSupportValidator.medianOf(in) == 3 && in[0] == 5;
        assert StructureSupportValidator.medianOf(new int[] {7}) == 7;
        System.out.println("StructureSoleYSelfCheck: all checks passed");
    }
}
