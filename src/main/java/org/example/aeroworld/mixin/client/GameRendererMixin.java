package org.example.aeroworld.mixin.client;

import net.minecraft.client.renderer.GameRenderer;
import org.example.aeroworld.command.GenOptState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * При {@code /aeroworld genopt on} вся отрисовка мира пропускается: ни чанков (в том числе потоки сборки мешей
 * Sodium и аналогов, которые запускаются из этого вызова), ни сущностей, ни частиц, ни Distant Horizons (он
 * рисует из render-событий уровня). GUI, чат и меню рисуются как обычно. Параметры метода не захватываются,
 * поэтому миксин не зависит от его сигнатуры.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"), cancellable = true)
    private void aeroworld$skipLevelRender(CallbackInfo ci) {
        if (GenOptState.renderOff) ci.cancel();
    }
}
