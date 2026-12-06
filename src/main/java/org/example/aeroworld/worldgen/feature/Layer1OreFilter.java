package org.example.aeroworld.worldgen.feature;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

public final class Layer1OreFilter {

    private static final BlockState BS_STONE     = Blocks.STONE    .defaultBlockState();
    private static final BlockState BS_DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();

    private Layer1OreFilter() {}

    public static void applyToChunk(ChunkAccess chunk) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int baseX = chunk.getPos().x << 4;
        int baseZ = chunk.getPos().z << 4;

        int sectionsCount = chunk.getSectionsCount();
        for (int si = 0; si < sectionsCount; si++) {
            int secBaseY = chunk.getSectionYFromSectionIndex(si) << 4;
            if (secBaseY > 320) break;

            LevelChunkSection section = chunk.getSection(si);
            if (section == null || section.hasOnlyAir()) continue;

            if (!section.getStates().maybeHas(Layer1OreFilter::isOre)) continue;

            BlockState replacement = stoneReplacement(secBaseY);
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = 0; y < 16; y++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (state.isAir()) continue;

                        if (isOre(state)) {
                            section.setBlockState(x, y, z, replacement);
                        }
                    }
                }
            }
        }
    }


    private static boolean isOre(BlockState s) {
        return s.is(Blocks.COAL_ORE)          || s.is(Blocks.DEEPSLATE_COAL_ORE)
            || s.is(Blocks.IRON_ORE)           || s.is(Blocks.DEEPSLATE_IRON_ORE)
            || s.is(Blocks.COPPER_ORE)         || s.is(Blocks.DEEPSLATE_COPPER_ORE)
            || s.is(Blocks.GOLD_ORE)           || s.is(Blocks.DEEPSLATE_GOLD_ORE)
            || s.is(Blocks.REDSTONE_ORE)       || s.is(Blocks.DEEPSLATE_REDSTONE_ORE)
            || s.is(Blocks.DIAMOND_ORE)        || s.is(Blocks.DEEPSLATE_DIAMOND_ORE)
            || s.is(Blocks.LAPIS_ORE)          || s.is(Blocks.DEEPSLATE_LAPIS_ORE)
            || s.is(Blocks.EMERALD_ORE)        || s.is(Blocks.DEEPSLATE_EMERALD_ORE)
            || s.is(Blocks.ANCIENT_DEBRIS)
            || s.is(Blocks.NETHER_QUARTZ_ORE)  || s.is(Blocks.NETHER_GOLD_ORE);
    }

    private static BlockState stoneReplacement(int y) {
        return y < 0 ? BS_DEEPSLATE : BS_STONE;
    }
}
