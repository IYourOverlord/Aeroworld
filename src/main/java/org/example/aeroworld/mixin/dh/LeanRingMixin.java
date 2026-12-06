package org.example.aeroworld.mixin.dh;

import net.minecraft.world.level.LevelHeightAccessor;
import org.example.aeroworld.worldgen.dh.AeroGenStageStats;
import org.example.aeroworld.worldgen.dh.AeroLeanRing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = {
        "com.seibel.distanthorizons.common.wrappers.worldGeneration.DhChunkGenerator_neoforge",
        "com.seibel.distanthorizons.common.wrappers.worldGeneration.chunkFileHandling.ChunkFileReader_neoforge",
        "com.seibel.distanthorizons.common.wrappers.worldGeneration.chunkFileHandling.ChunkFileReader",
        "com.seibel.distanthorizons.core.dataObjects.transformers.LodDataBuilder"
}, remap = false)
public class LeanRingMixin {

    private static final String CREATE_WRAPPER = "CreateProtoChunkWrapper";
    private static final String GENERATE_DIRECT =
            "Lcom/seibel/distanthorizons/common/wrappers/worldGeneration/DhChunkGenerator_neoforge;generateDirect";
    private static final String BAKE_LIGHT = "Lcom/seibel/distanthorizons/core/generation/DhLightingEngine;bakeChunkBlockLighting";
    private static final String HEIGHT_MAPS = "createDhHeightMaps";

    @Inject(method = "generateChunks", at = @At("HEAD"), require = 0)
    private void aeroworld$batchBegin(CallbackInfo ci) {
        AeroLeanRing.reset();
        AeroLeanRing.begin(AeroGenStageStats.BATCH);
    }

    @Inject(method = "generateChunks", at = @At("RETURN"), require = 0)
    private void aeroworld$batchEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.BATCH);
    }

    @Inject(method = "generateChunks", at = @At(value = "INVOKE", target = CREATE_WRAPPER), require = 0)
    private void aeroworld$ringBegin(CallbackInfo ci) {
        AeroLeanRing.begin(AeroGenStageStats.RING);
    }

    @Inject(method = "generateChunks", at = @At(value = "INVOKE", target = CREATE_WRAPPER, shift = At.Shift.AFTER), require = 0)
    private void aeroworld$ringEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.RING);
    }

    @Inject(method = "generateChunks", at = @At(value = "INVOKE", target = GENERATE_DIRECT), require = 0)
    private void aeroworld$directBegin(CallbackInfo ci) {
        AeroLeanRing.begin(AeroGenStageStats.DIRECT);
    }

    @Inject(method = "generateChunks", at = @At(value = "INVOKE", target = GENERATE_DIRECT, shift = At.Shift.AFTER), require = 0)
    private void aeroworld$directEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.DIRECT);
    }

    @Inject(method = "generateDirect", at = @At(value = "INVOKE", target = BAKE_LIGHT), require = 0)
    private void aeroworld$lightBegin(CallbackInfo ci) {
        AeroLeanRing.begin(AeroGenStageStats.LIGHT);
    }

    @Inject(method = "generateDirect", at = @At(value = "INVOKE", target = BAKE_LIGHT, shift = At.Shift.AFTER), require = 0)
    private void aeroworld$lightEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.LIGHT);
    }

    @Inject(method = {"generateDirect", "generateChunks"}, at = @At(value = "INVOKE", target = HEIGHT_MAPS), require = 0)
    private void aeroworld$hmapBegin(CallbackInfo ci) {
        AeroLeanRing.begin(AeroGenStageStats.HMAP);
    }

    @Inject(method = {"generateDirect", "generateChunks"}, at = @At(value = "INVOKE", target = HEIGHT_MAPS, shift = At.Shift.AFTER), require = 0)
    private void aeroworld$hmapEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.HMAP);
    }

    @Inject(method = "createFromChunk", at = @At("HEAD"), require = 0)
    private static void aeroworld$lodBuildBegin(CallbackInfoReturnable<?> cir) {
        AeroLeanRing.begin(AeroGenStageStats.LODBUILD);
    }

    @Inject(method = "createFromChunk", at = @At("RETURN"), require = 0)
    private static void aeroworld$lodBuildEnd(CallbackInfoReturnable<?> cir) {
        AeroLeanRing.end(AeroGenStageStats.LODBUILD);
    }

    @ModifyArg(method = "CreateProtoChunk",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ProtoChunk;<init>"),
            index = 2, require = 0)
    private static LevelHeightAccessor aeroworld$leanRingHeight(LevelHeightAccessor level) {
        return AeroLeanRing.height(level);
    }
}
