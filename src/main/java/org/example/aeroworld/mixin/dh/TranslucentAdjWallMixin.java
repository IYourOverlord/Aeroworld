package org.example.aeroworld.mixin.dh;

import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.AdjacentColumnSets;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.LodQuadBuilder;
import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderSet;
import com.seibel.distanthorizons.core.enums.EDhDirection;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;
import com.seibel.distanthorizons.core.util.objects.pooling.PhantomArrayList.PhantomArrayListCheckout;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import com.seibel.distanthorizons.coreapi.util.ColorUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.ColumnBox", remap = false)
public class TranslucentAdjWallMixin {

    @Inject(method = "makeAdjVerticalQuad(Lcom/seibel/distanthorizons/core/dataObjects/render/bufferBuilding/LodQuadBuilder;"
            + "Lcom/seibel/distanthorizons/core/util/objects/pooling/PhantomArrayList/PhantomArrayListCheckout;"
            + "Lcom/seibel/distanthorizons/core/wrapperInterfaces/world/IClientLevelWrapper;"
            + "Lcom/seibel/distanthorizons/core/dataObjects/render/columnViews/ColumnRenderView;"
            + "[SLcom/seibel/distanthorizons/core/dataObjects/render/bufferBuilding/AdjacentColumnSets;"
            + "ZILcom/seibel/distanthorizons/core/enums/EDhDirection;SSSSSIIBBS"
            + "Lcom/seibel/distanthorizons/core/dataObjects/render/textures/BlockRenderSet;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void aeroworld$skipTranslucentWallToEmptyNeighbour(
            LodQuadBuilder builder, PhantomArrayListCheckout checkout, IClientLevelWrapper levelWrapper,
            ColumnRenderView adjView, short[] textureIds, AdjacentColumnSets adjSets, boolean sameDetail, int caveCullingMaxY,
            EDhDirection direction, short x, short y, short z, short width, short height,
            int color, int dataPointColor, byte irisMaterialId, byte blockLight, short topDrops, BlockRenderSet waterloggedSet,
            CallbackInfo ci) {
        if (adjView != null && ColorUtil.getAlpha(color) < 255
                && (adjView.size == 0 || RenderDataPointUtil.hasZeroHeight(adjView.get(0))
                || aeroworld$hasTranslucentOverlap(adjView, y, y + height))) {
            ci.cancel();
        }
    }

    private static boolean aeroworld$hasTranslucentOverlap(ColumnRenderView adjView, int yMin, int yMax) {
        for (int i = 0; i < adjView.size; i++) {
            long p = adjView.get(i);
            if (RenderDataPointUtil.doesDataPointExist(p) && RenderDataPointUtil.getAlpha(p) < 255
                    && RenderDataPointUtil.getYMin(p) < yMax && RenderDataPointUtil.getYMax(p) > yMin) {
                return true;
            }
        }
        return false;
    }
}
