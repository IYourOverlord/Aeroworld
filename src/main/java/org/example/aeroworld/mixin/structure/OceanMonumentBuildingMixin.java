package org.example.aeroworld.mixin.structure;

import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.example.aeroworld.worldgen.layer.Layer1TerrainGenerator;
import org.example.aeroworld.worldgen.structure.DeepLakeMonumentPlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.world.level.levelgen.structure.structures.OceanMonumentPieces$MonumentBuilding",
        remap = false)
public abstract class OceanMonumentBuildingMixin {

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 39), remap = false)
    private static int aeroworld$monumentBottomY(int vanilla) {
        Integer minY = DeepLakeMonumentPlacement.MONUMENT_MIN_Y.get();
        return minY != null ? minY : vanilla;
    }

    @Redirect(method = "postProcess",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I", remap = false),
            remap = false)
    private int aeroworld$monumentWaterTop(int seaLevel, int vanillaTop) {
        return ((StructurePiece) (Object) this).getBoundingBox().minY() < 0
                ? Layer1TerrainGenerator.SEA_LEVEL : Math.max(seaLevel, vanillaTop);
    }
}
