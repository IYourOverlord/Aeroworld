package org.example.aeroworld.mixin.dh;

import com.seibel.distanthorizons.core.util.threading.PriorityTaskPicker;
import com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil;
import org.example.aeroworld.command.GenOptState;
import org.example.aeroworld.worldgen.dh.AeroThroughputLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil", remap = false)
public class WorldGenSpeedGateMixin {

    @Inject(method = "worldGenThreadsCanRun", at = @At("HEAD"), cancellable = true)
    private static void aeroworld$yieldToRendering(CallbackInfoReturnable<Boolean> info) {
        PriorityTaskPicker.Executor renderLoader = ThreadPoolUtil.getRenderLoadingExecutor();
        int queueSize = renderLoader != null ? renderLoader.getQueueSize() : 0;
        boolean renderingIsBehind = renderLoader != null && queueSize > AeroThroughputLimits.renderYieldLimit();
        AeroThroughputLimits.recordRenderGateCheck(renderingIsBehind, queueSize);
        if (renderingIsBehind) {
            info.setReturnValue(false);
        }
    }

    @Inject(method = "updatePropagatorThreadsCanRun", at = @At("HEAD"), cancellable = true, require = 0)
    private static void aeroworld$pausePropagation(CallbackInfoReturnable<Boolean> info) {
        if (GenOptState.PAUSE_PROPAGATION && GenOptState.active) {
            info.setReturnValue(false);
        }
    }
}