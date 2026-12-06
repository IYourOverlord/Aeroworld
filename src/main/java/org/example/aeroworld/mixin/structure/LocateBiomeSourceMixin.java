package org.example.aeroworld.mixin.structure;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.example.aeroworld.worldgen.AeroWorldChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ServerLevel.class, remap = false)
public abstract class LocateBiomeSourceMixin {

    @Redirect(method = "findClosestBiome3d",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBiomeSource()Lnet/minecraft/world/level/biome/BiomeSource;",
                    remap = false),
            remap = false)
    private BiomeSource aeroworld$locateUsesFieldSource(ChunkGenerator generator) {
        return generator instanceof AeroWorldChunkGenerator aero ? aero.fieldBiomeSource() : generator.getBiomeSource();
    }
}
