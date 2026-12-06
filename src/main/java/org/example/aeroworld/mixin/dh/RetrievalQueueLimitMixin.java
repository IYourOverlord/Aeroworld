package org.example.aeroworld.mixin.dh;

import org.example.aeroworld.worldgen.dh.AeroThroughputLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "com.seibel.distanthorizons.core.file.fullDatafile.GeneratedFullDataSourceProvider", remap = false)
public class RetrievalQueueLimitMixin {

    @ModifyConstant(method = "getMaxRetrievalQueueCount()I", constant = @Constant(intValue = 20))
    private static int aeroworld$deepenRetrievalLimit(int requestsPerThread) {
        return requestsPerThread * AeroThroughputLimits.queueScale();
    }
}