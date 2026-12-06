package org.example.aeroworld.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
            setQuiet(mc, fpsCapped);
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

    private static boolean quiet;
    private static double savedMasterVolume;
    private static ParticleStatus savedParticles;
    private static boolean savedPauseOnLostFocus;

    private static void setQuiet(Minecraft mc, boolean on) {
        if (on == quiet) return;
        quiet = on;
        var master = mc.options.getSoundSourceOptionInstance(SoundSource.MASTER);
        if (on) {
            savedMasterVolume = master.get();
            savedParticles = mc.options.particles().get();
            savedPauseOnLostFocus = mc.options.pauseOnLostFocus;
            master.set(0.0);
            mc.options.particles().set(ParticleStatus.MINIMAL);
            mc.options.pauseOnLostFocus = false;
            mc.getSoundManager().stop();
            mc.getMusicManager().stopPlaying();
        } else {
            master.set(savedMasterVolume);
            mc.options.particles().set(savedParticles);
            mc.options.pauseOnLostFocus = savedPauseOnLostFocus;
            if (mc.level != null) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BELL_BLOCK, 1.0F));
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!GenOptState.renderOff) return;
        Minecraft mc = Minecraft.getInstance();
        event.getGuiGraphics().drawString(mc.font,
                net.minecraft.network.chat.Component.translatable("hud.aeroworld.genopt.render_off"),
                8, 8, 0xFFFFFF);
    }
}
