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

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"), cancellable = true)
    private void aeroworld$skipLevelRender(CallbackInfo ci) {
        if (GenOptState.renderOff) {
            GenOptMode.runDhRenderTasks();
            RenderSystem.clearColor(0f, 0f, 0f, 1f);
            RenderSystem.clear(16640, Minecraft.ON_OSX);
            ci.cancel();
        }
    }
}
