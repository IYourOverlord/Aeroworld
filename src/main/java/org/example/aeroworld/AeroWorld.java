package org.example.aeroworld;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.exampl.physical_structures.api.PhysicalStructureDefinition;
import org.exampl.physical_structures.api.PhysicalStructures;
import org.example.aeroworld.config.AeroWorldConfig;
import org.example.aeroworld.command.AeroWorldCommands;
import org.example.aeroworld.event.AeroStructureListener;
import org.example.aeroworld.event.ProximityTriggerHandler;
import org.example.aeroworld.event.SpawnerProximityHandler;
import org.example.aeroworld.event.ShorelineWaveHandler;
import org.example.aeroworld.registry.AeroRegistries;
import org.example.aeroworld.structure.IslandStructureScheduler;
import org.example.aeroworld.structure.StructureSizeCache;
import org.example.aeroworld.worldgen.biome.AeroBiomeRegistryCache;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import org.slf4j.Logger;

@Mod(AeroWorld.MOD_ID)
public class AeroWorld {

    public static final String MOD_ID = "aeroworld";
    public static final Logger LOGGER  = LogUtils.getLogger();

    public static IslandStructureScheduler structureScheduler;

    public AeroWorld(IEventBus modEventBus, ModContainer modContainer) {

        AeroWorldConfig.register(modContainer);
        AeroRegistries.register(modEventBus);

        structureScheduler = new IslandStructureScheduler();

        modEventBus.addListener(this::onLoadComplete);

        NeoForge.EVENT_BUS.addListener(this::onAddReloadListeners);

        NeoForge.EVENT_BUS.addListener(AeroBiomeRegistryCache::onServerAboutToStart);
        NeoForge.EVENT_BUS.addListener(AeroBiomeRegistryCache::onServerStopped);

        NeoForge.EVENT_BUS.register(new ProximityTriggerHandler());
        NeoForge.EVENT_BUS.register(new SpawnerProximityHandler());
        NeoForge.EVENT_BUS.register(new ShorelineWaveHandler());
        NeoForge.EVENT_BUS.register(AeroStructureListener.class);

        NeoForge.EVENT_BUS.addListener(AeroWorldCommands::register);

        NeoForge.EVENT_BUS.addListener(org.example.aeroworld.worldgen.dh.AeroPlayerAnchors::onLevelTick);

        org.example.aeroworld.worldgen.dh.AeroSeedWorldGenBinding.registerIfDhPresent();
    }


    private void onLoadComplete(FMLLoadCompleteEvent event) {
        registerAeroStructures();
    }

    private static void registerAeroStructures() {
        safeRegister(new PhysicalStructureDefinition(
                ResourceLocation.fromNamespaceAndPath("physical_structures", "tank21"),
                ResourceLocation.fromNamespaceAndPath("physical_structures", "structures/tank21.nbt"),
                Rotation.NONE,
                20
        ));


    }

    private static void safeRegister(PhysicalStructureDefinition def) {
        try {
            if (PhysicalStructures.isRegistered(def.id())) {
            } else {
                PhysicalStructures.registerStructure(def);
            }
        } catch (Exception e) {
            LOGGER.error("[AeroWorld] Failed to register structure {}: {}", def.id(), e.getMessage());
        }
    }


    private void onAddReloadListeners(AddReloadListenerEvent event) {
        StructureSizeCache.invalidate();
    }
}