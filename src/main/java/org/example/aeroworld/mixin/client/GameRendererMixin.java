package org.example.aeroworld.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.example.aeroworld.command.GenOptMode;
import org.example.aeroworld.command.GenOptState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * При {@code /aeroworld genopt on} вся отрисовка мира пропускается: ни чанков (в том числе потоки сборки мешей
 * Sodium и аналогов, которые запускаются из этого вызова), ни сущностей, ни частиц, ни Distant Horizons (он
 * рисует из render-событий уровня). GUI, чат и меню рисуются как обычно. Задачи DH на render-потоке (выгрузка
 * буферов LOD, без неё сборка LOD встаёт) выполняются здесь же вместо его пропущенного хука. Параметры метода не захватываются,
 * поэтому миксин не зависит от его сигнатуры.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"), cancellable = true)
    private void aeroworld$skipLevelRender(CallbackInfo ci) {
        if (GenOptState.renderOff) {
            GenOptMode.runDhRenderTasks();
            // Буфер кадра чистит сам renderLevel (в LevelRenderer): без этого GUI рисуется поверх прошлого кадра.
            // Цвет очистки тоже его (цвет неба): ставим чёрный.
            RenderSystem.clearColor(0f, 0f, 0f, 1f);
            RenderSystem.clear(16640, Minecraft.ON_OSX); // GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT
            ci.cancel();
        }
    }
}
