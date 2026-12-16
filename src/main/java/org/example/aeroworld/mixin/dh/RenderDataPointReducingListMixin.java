package org.example.aeroworld.mixin.dh;

import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import org.example.aeroworld.worldgen.dh.AeroVerticalReduce;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.LongPredicate;

@Mixin(targets = "com.seibel.distanthorizons.core.util.RenderDataPointReducingList", remap = false)
public class RenderDataPointReducingListMixin {

    @Redirect(
            method = "removeLeastImportantSegments(I)Z",
            at = @At(value = "INVOKE", target = "Lcom/seibel/distanthorizons/core/util/RenderDataPointReducingList;isModel(I)Z"),
            remap = false
    )
    private boolean aeroworld$preventAirGapFill(RenderDataPointReducingList self, int higher) {
        return AeroVerticalReduce.shouldBlockGapMerge(self, higher);
    }

    @Inject(method = "forceBottomToMerge(I)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void aeroworld$forceReduceWithoutAirBridge(int target, CallbackInfo ci) {
        if (target <= 0) {
            return;
        }
        RenderDataPointReducingList self = (RenderDataPointReducingList) (Object) this;
        AeroVerticalReduce.forceReduceWithoutAirBridge(self, target);
        ci.cancel();
    }

    @Inject(
            method = "reduceToOne(Lcom/seibel/distanthorizons/core/dataObjects/render/columnViews/ColumnRenderView;Ljava/util/function/LongPredicate;)J",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void aeroworld$reduceToOneWithoutAirBridge(
            ColumnRenderView view, LongPredicate isModel, CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(AeroVerticalReduce.reduceToOneWithoutAirBridge(view, isModel));
    }
}
