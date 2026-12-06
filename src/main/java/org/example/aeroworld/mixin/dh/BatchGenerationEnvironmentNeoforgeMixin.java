package org.example.aeroworld.mixin.dh;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.seibel.distanthorizons.common.wrappers.worldGeneration.DhChunkGenerator_neoforge", remap = false)
public abstract class BatchGenerationEnvironmentNeoforgeMixin
{

	@Redirect(
			method = "generateChunks",
			at = @At(
					value = "FIELD",
					target = "Lcom/seibel/distanthorizons/common/wrappers/worldGeneration/DhChunkGenerator_neoforge;MAX_WORLD_GEN_CHUNK_BORDER_NEEDED:I",
					opcode = org.objectweb.asm.Opcodes.GETSTATIC
			),
			remap = false
	)
	private static int aeroworld$overrideWorldGenBorder()
	{
		return org.example.aeroworld.worldgen.dh.AeroThroughputLimits.WORLD_GEN_BORDER;
	}

	private static final String GET_ITERATOR =
			"Lcom/seibel/distanthorizons/common/wrappers/worldGeneration/ChunkPosGenStream_neoforge;getIterator(IIII)Ljava/util/Iterator;";

	@ModifyArg(method = "generateChunks", at = @At(value = "INVOKE", target = GET_ITERATOR, ordinal = 0), index = 3, remap = false)
	private static int aeroworld$expandExistingChunkIteratorBorder(int extraRadius)
	{
		return extraRadius + org.example.aeroworld.worldgen.dh.AeroThroughputLimits.WORLD_GEN_BORDER;
	}

	@ModifyArg(method = "generateChunks", at = @At(value = "INVOKE", target = GET_ITERATOR, ordinal = 1), index = 3, remap = false)
	private static int aeroworld$expandEmptyChunkIteratorBorder(int extraRadius)
	{
		return extraRadius + org.example.aeroworld.worldgen.dh.AeroThroughputLimits.WORLD_GEN_BORDER;
	}
}
