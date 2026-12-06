package org.example.aeroworld.mixin.dh;

import org.example.aeroworld.worldgen.dh.AeroThroughputLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil", remap = false)
public class RenderLoaderPriorityMixin {

    @ModifyConstant(method = "setupThreadPools", constant = @Constant(intValue = 6), require = 0)
    private static int aeroworld$renderLoaderPriority(int dhPriority) {
        AeroThroughputLimits.logRenderLoaderPriorityOnce(dhPriority);
        return AeroThroughputLimits.RENDER_LOADER_PRIORITY;
    }
}
