package org.example.aeroworld.worldgen.column;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.example.aeroworld.worldgen.cache.BodyType;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.layer.HighIslandGenerator;

import javax.annotation.Nullable;

public final class AeroStructureCover {

    public record StructureColumn(int bottomY, int topY, BlockState state) {}

    public enum Kind {
        NONE,
        END_CITY
    }

    public static final int END_CITY_CLEARANCE = 16;
    public static final int END_CITY_BASE_RADIUS = 4;
    public static final int END_CITY_BASE_HEIGHT = 5;
    public static final int END_CITY_TOWER_RADIUS = 1;
    public static final int END_CITY_TOP_OFFSET = 36;

    private static final BlockState BS_END_STONE_BRICKS = Blocks.END_STONE_BRICKS.defaultBlockState();
    private static final BlockState BS_PURPUR = Blocks.PURPUR_BLOCK.defaultBlockState();

    private AeroStructureCover() {}


    public static Kind solve(int chunkX, int chunkZ,
                             @Nullable HighIslandGenerator highIslands) {
        if (highIslands != null) {
            LongArrayList centres = highIslands.getCachedIslandCentresForChunk(chunkX, chunkZ);
            for (int i = 0; i < centres.size(); i++) {
                long packed = centres.getLong(i);
                int bx = ChunkKey.x(packed);
                int bz = ChunkKey.z(packed);
                if ((bx >> 4) != chunkX || (bz >> 4) != chunkZ) continue;
                IslandData d = highIslands.getIslandData(bx, bz);
                if (d.bodyType == BodyType.PLANET) return Kind.END_CITY;
            }
        }

        return Kind.NONE;
    }


    @Nullable
    public static StructureColumn sampleLayer3PlanetStructure(
            int x, int z, @Nullable IslandData planet, @Nullable HighIslandGenerator highIslands) {
        if (planet == null || highIslands == null || planet.bodyType != BodyType.PLANET) return null;

        int adx = Math.abs(x - planet.cx);
        int adz = Math.abs(z - planet.cz);
        if (adx > END_CITY_BASE_RADIUS || adz > END_CITY_BASE_RADIUS) return null;

        int surfaceY = highIslands.getEllipsoidTopY(planet.cx, planet.cz, planet);
        int startY = surfaceY + END_CITY_CLEARANCE;

        if (adx <= END_CITY_TOWER_RADIUS && adz <= END_CITY_TOWER_RADIUS) {
            return new StructureColumn(startY + END_CITY_BASE_HEIGHT,
                    startY + END_CITY_TOP_OFFSET, BS_PURPUR);
        }
        return new StructureColumn(startY, startY + END_CITY_BASE_HEIGHT - 1, BS_END_STONE_BRICKS);
    }
}
