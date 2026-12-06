package org.example.aeroworld.mixin.structure;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressStructure;
import org.example.aeroworld.worldgen.AeroWorldChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = NetherFortressStructure.class, remap = false)
public abstract class NetherFortressStructureMixin {

    @Redirect(
            method = "generatePieces",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/structure/pieces/StructurePiecesBuilder;moveInsideHeights(Lnet/minecraft/util/RandomSource;II)V",
                    remap = false
            ),
            remap = false
    )
    private static void aeroworld$placeFortressInMainCave(StructurePiecesBuilder collector,
                                                          RandomSource random, int minY, int maxY) {
        if (!AeroWorldChunkGenerator.IS_GENERATING.get()) {
            collector.moveInsideHeights(random, minY, maxY);
            return;
        }

        int caveBottom = -55;
        int caveTop    = -50;

        BoundingBox current = collector.getBoundingBox();
        int span = current.getYSpan();
        int range = Math.max(1, (caveTop - caveBottom + 1) - span);
        int targetMinY = caveBottom + (range > 1 ? random.nextInt(range) : 0);
        int offset = targetMinY - current.minY();

        collector.offsetPiecesVertically(offset);
    }
}