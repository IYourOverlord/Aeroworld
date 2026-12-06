package org.example.aeroworld.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import org.exampl.physical_structures.api.event.PhysicalStructurePlacedEvent;
import org.example.aeroworld.AeroWorld;

public final class AeroStructureListener {

    @SubscribeEvent
    public static void onStructurePlaced(PhysicalStructurePlacedEvent event) {
        ServerLevel level  = event.level();
        BlockPos    origin = event.origin();


        level.playSound(
                null,
                origin,
                SoundEvents.ANVIL_LAND,
                SoundSource.BLOCKS,
                1.5f,
                0.6f
        );

    }
}