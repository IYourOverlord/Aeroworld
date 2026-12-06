package org.example.aeroworld.mixin.dh;

import org.example.aeroworld.worldgen.dh.AeroThroughputLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.seibel.distanthorizons.core.util.WorldGenUtil", remap = false)
public class WorldGenUtilRegenRadiusMixin {

    @Inject(method = "getMaxRegenDistanceInBlocks()I", at = @At("HEAD"), cancellable = true)
    private static void aeroworld$regenInsideRealRadius(CallbackInfoReturnable<Integer> info) {
        int radius = AeroThroughputLimits.realRadiusBlocks();
        info.setReturnValue(radius > 0 ? 2 * radius + 128 : 0);
    }
}