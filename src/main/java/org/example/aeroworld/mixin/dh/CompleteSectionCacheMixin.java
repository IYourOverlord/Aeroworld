package org.example.aeroworld.mixin.dh;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.example.aeroworld.worldgen.dh.AeroCompleteSectionCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.seibel.distanthorizons.core.file.fullDatafile.GeneratedFullDataSourceProvider", remap = false)
public abstract class CompleteSectionCacheMixin {

    @Inject(method = "getPositionsToRetrieve(JB)Lit/unimi/dsi/fastutil/longs/LongArrayList;",
            at = @At("HEAD"), cancellable = true)
    private void aeroworld$shortCircuitComplete(long pos, byte generatorDetailLevel,
                                                 CallbackInfoReturnable<LongArrayList> cir) {
        try {
            if (AeroCompleteSectionCache.isConfirmedComplete(pos, generatorDetailLevel)) {
                AeroCompleteSectionCache.recordHit();
                cir.setReturnValue(new LongArrayList());
            } else {
                AeroCompleteSectionCache.recordMiss();
            }
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "getPositionsToRetrieve(JB)Lit/unimi/dsi/fastutil/longs/LongArrayList;",
            at = @At("RETURN"))
    private void aeroworld$recordComplete(long pos, byte generatorDetailLevel,
                                           CallbackInfoReturnable<LongArrayList> cir) {
        try {
            LongArrayList result = cir.getReturnValue();
            if (result != null && result.isEmpty()) {
                AeroCompleteSectionCache.markComplete(pos, generatorDetailLevel);
            }
        } catch (Throwable ignored) {
        }
    }
}
