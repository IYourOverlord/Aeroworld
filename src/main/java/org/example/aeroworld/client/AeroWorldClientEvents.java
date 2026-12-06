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

@EventBusSubscriber(modid = AeroWorld.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class AeroWorldClientEvents {

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
    }

    private static final int GENOPT_FPS = 30;
    private static boolean fpsCapped;
    private static int savedFramerateLimit;
    private static int savedRenderDistance = -1;
    private static int savedSimulationDistance;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            GenOptState.renderOff = false;
            GenOptState.minDistance = false;
        }
        if (GenOptState.renderOff != fpsCapped) {
            fpsCapped = GenOptState.renderOff;
            if (fpsCapped) savedFramerateLimit = mc.options.framerateLimit().get();
            mc.options.framerateLimit().set(fpsCapped ? GENOPT_FPS : savedFramerateLimit);
        }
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
