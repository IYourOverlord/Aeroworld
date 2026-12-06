package org.example.aeroworld.mixin.dh;

import java.util.concurrent.atomic.AtomicInteger;

import com.seibel.distanthorizons.core.generation.queues.WorldGenerationQueue;
import com.seibel.distanthorizons.core.generation.tasks.DataSourceRetrievalTask;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import org.example.aeroworld.worldgen.dh.AeroHybridStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.seibel.distanthorizons.core.generation.queues.WorldGenerationQueue", remap = false)
public class QueueOrderStatsMixin {

    @Inject(method = "startWorldGenTaskGroup", at = @At("HEAD"))
    private void aeroworld$statsLeafStart(DataSourceRetrievalTask task, CallbackInfo info) {
        try {
            long leaf = task.pos;
            if (!AeroHybridStats.ENABLED || DhSectionPos.getDetailLevel(leaf) != DhSectionPos.SECTION_BLOCK_DETAIL_LEVEL) {
                return;
            }
            AtomicInteger coarse = new AtomicInteger();
            AtomicInteger ancestors = new AtomicInteger();
            ((WorldGenerationQueue) (Object) this).requestPosExistsWhere(p -> {
                if (DhSectionPos.getDetailLevel(p) > DhSectionPos.SECTION_BLOCK_DETAIL_LEVEL) {
                    coarse.incrementAndGet();
                    if (DhSectionPos.contains(p, leaf)) ancestors.incrementAndGet();
                }
                return false;
            });
            AeroHybridStats.onLeafStart(coarse.get(), ancestors.get(), DhSectionPos.getX(leaf), DhSectionPos.getZ(leaf));
        } catch (Throwable ignored) {
        }
    }
}
