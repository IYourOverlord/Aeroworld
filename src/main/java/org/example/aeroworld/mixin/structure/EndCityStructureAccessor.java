package org.example.aeroworld.mixin.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = EndCityStructure.class, remap = false)
public interface EndCityStructureAccessor {

    @Invoker("generatePieces")
    void aeroworld$invokeGeneratePieces(StructurePiecesBuilder builder, BlockPos startPos,
                                         Rotation rotation, Structure.GenerationContext context);
}
