package org.example.aeroworld.worldgen.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

public final class SectionDirectChunkWriter implements ChunkWriter {

    private final LevelChunkSection[] sections;
    private final int minSectionY;

    public SectionDirectChunkWriter(ChunkAccess chunk) {
        this.sections    = chunk.getSections();
        this.minSectionY = chunk.getMinSection();
    }

    @Override
    public void setBlockState(int wx, int wy, int wz, BlockState state) {
        int sectionIndex = (wy >> 4) - minSectionY;
        if (sectionIndex < 0 || sectionIndex >= sections.length) return;

        LevelChunkSection section = sections[sectionIndex];
        section.setBlockState(
                wx & 15,
                wy & 15,
                wz & 15,
                state,
                false
        );
    }

    @Override
    public BlockState getBlockState(int wx, int wy, int wz) {
        int sectionIndex = (wy >> 4) - minSectionY;
        if (sectionIndex < 0 || sectionIndex >= sections.length) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }

        LevelChunkSection section = sections[sectionIndex];
        return section.getBlockState(wx & 15, wy & 15, wz & 15);
    }
}
