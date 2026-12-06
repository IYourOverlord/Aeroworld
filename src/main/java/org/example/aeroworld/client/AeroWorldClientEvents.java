package org.example.aeroworld.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.example.aeroworld.AeroWorld;
import org.example.aeroworld.command.GenOptState;

/**
 * Client-only event handler.
 * Handles UI customization for the AeroWorld world preset on the world creation screen.
 *
 * The world preset button itself is registered via the datapack tag system
 * (data/minecraft/tags/worldgen/world_preset/normal.json).
 * This class handles any additional client-side rendering tweaks.
 */
@EventBusSubscriber(modid = AeroWorld.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class AeroWorldClientEvents {

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        // Reserved for future UI customization:
        // - Custom icon for the AeroWorld preset button
        // - Layer info overlay
        // The world preset button is already injected by Minecraft's built-in
        // WorldPreset system via the normal.json tag.
    }

    /** FPS, пока мир не рисуется (genopt on): кадр дешёвый, лишние кадры только отнимают процессор. */
    private static final int GENOPT_FPS = 30;
    /** true: лимит FPS сейчас наш. DH берёт бюджет задач render-потока из этой настройки, поэтому меняем настройку, а не окно. */
    private static boolean fpsCapped;
    private static int savedFramerateLimit;
    /** Настройки клиента до genopt (-1: не меняли). */
    private static int savedRenderDistance = -1;
    private static int savedSimulationDistance;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        // Вышли из мира (или сервер остановился): флаг не должен пережить мир, иначе следующий мир открылся бы чёрным.
        if (mc.level == null) {
            GenOptState.renderOff = false;
            GenOptState.minDistance = false;
        }
        if (GenOptState.renderOff != fpsCapped) {
            fpsCapped = GenOptState.renderOff;
            if (fpsCapped) savedFramerateLimit = mc.options.framerateLimit().get();
            mc.options.framerateLimit().set(fpsCapped ? GENOPT_FPS : savedFramerateLimit);
        }
        // Сервер одиночной игры каждый тик берёт дальности из настроек клиента, поэтому меняем их здесь и возвращаем.
        // Пока genopt включён, не сохраняйте настройки (окно настроек, F11): в options.txt попадут минимальные значения.
        if (GenOptState.minDistance && savedRenderDistance < 0) {
            savedRenderDistance = mc.options.renderDistance().get();
            savedSimulationDistance = mc.options.simulationDistance().get();
            mc.options.renderDistance().set(2);
            mc.options.simulationDistance().set(5);
        } else if (!GenOptState.minDistance && savedRenderDistance >= 0) {
            mc.options.renderDistance().set(savedRenderDistance);
            mc.options.simulationDistance().set(savedSimulationDistance);
            savedRenderDistance = -1;
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!GenOptState.renderOff) return;
        Minecraft mc = Minecraft.getInstance();
        event.getGuiGraphics().drawString(mc.font,
                "AeroWorld genopt: рендер мира выключен, все ресурсы на загрузку чанков. Вернуть: /aeroworld genopt off",
                8, 8, 0xFFFFFF);
    }
}
