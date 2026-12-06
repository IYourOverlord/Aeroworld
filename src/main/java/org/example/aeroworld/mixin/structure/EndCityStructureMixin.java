package org.example.aeroworld.mixin.structure;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;
import org.example.aeroworld.worldgen.AeroWorldChunkGenerator;
import org.example.aeroworld.worldgen.cache.BodyType;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.layer.HighIslandGenerator;
import org.example.aeroworld.worldgen.noise.IslandPlacer;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

@Mixin(value = EndCityStructure.class, remap = false)
public abstract class EndCityStructureMixin {

    private static final int END_CITY_CLEARANCE = 16;

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Field TEMPLATE_NAME_FIELD;

    private static final Field PIECES_FIELD;

    static {
        Field templateNameField = null;
        try {
            Class<?> templateStructurePiece = Class.forName(
                    "net.minecraft.world.level.levelgen.structure.TemplateStructurePiece");
            templateNameField = templateStructurePiece.getDeclaredField("templateName");
            templateNameField.setAccessible(true);
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.error("[AeroWorld] Не удалось получить доступ к TemplateStructurePiece.templateName рефлексией — фильтр корабля End City отключён", e);
        }
        TEMPLATE_NAME_FIELD = templateNameField;

        Field piecesField = null;
        try {
            piecesField = StructurePiecesBuilder.class.getDeclaredField("pieces");
            piecesField.setAccessible(true);
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.error("[AeroWorld] Не удалось получить доступ к StructurePiecesBuilder.pieces рефлексией — фильтр корабля End City отключён", e);
        }
        PIECES_FIELD = piecesField;
    }

    private static boolean aeroworld$isShipPiece(StructurePiece piece) {
        if (TEMPLATE_NAME_FIELD == null) return false;
        try {
            Object value = TEMPLATE_NAME_FIELD.get(piece);
            if (value instanceof ResourceLocation location) {
                return location.getPath().contains("ship");
            }
        } catch (IllegalAccessException | IllegalArgumentException ignored) {
        }
        return false;
    }

    @Inject(
            method = "findGenerationPoint",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void aeroworld$startAtPlanetCentre(Structure.GenerationContext context,
                                               CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        if (!(context.chunkGenerator() instanceof AeroWorldChunkGenerator aeroGen)) {
            return;
        }

        HighIslandGenerator highIslands = aeroGen.getHighIslands();
        if (highIslands == null) {
            cir.setReturnValue(Optional.empty());
            return;
        }

        int chunkX = context.chunkPos().x;
        int chunkZ = context.chunkPos().z;

        IslandPlacer placer = highIslands.getPlacer();
        LongArrayList centres = placer.getIslandCentresForChunk(chunkX, chunkZ, highIslands.getSearchRadius());

        for (int i = 0; i < centres.size(); i++) {
            long packed = centres.getLong(i);
            int islandBlockX = ChunkKey.x(packed);
            int islandBlockZ = ChunkKey.z(packed);

            if ((islandBlockX >> 4) != chunkX || (islandBlockZ >> 4) != chunkZ) continue;

            IslandData data = highIslands.getIslandData(islandBlockX, islandBlockZ);
            if (data.bodyType != BodyType.PLANET) {
                cir.setReturnValue(Optional.empty());
                return;
            }

            int surfaceY = highIslands.getEllipsoidTopY(data.cx, data.cz, data);
            int startY = surfaceY + END_CITY_CLEARANCE;

            BlockPos startPos = new BlockPos(data.cx, startY, data.cz);
            Rotation rotation = Rotation.getRandom(context.random());

            LOGGER.info("[AeroWorld] EndCity start forced: chunk=({},{}) planetCentre=({},{}) boundingTopY={} surfaceY={} startY={} rotation={}",
                    chunkX, chunkZ, data.cx, data.cz, data.topY, surfaceY, startY, rotation);

            cir.setReturnValue(Optional.of(new Structure.GenerationStub(startPos, builder -> {
                EndCityStructureAccessor accessor = (EndCityStructureAccessor) (Object) this;
                accessor.aeroworld$invokeGeneratePieces(builder, startPos, rotation, context);
                aeroworld$stripShipPieces(builder, chunkX, chunkZ);
            })));
            return;
        }

        cir.setReturnValue(Optional.empty());
    }

    private void aeroworld$stripShipPieces(StructurePiecesBuilder builder, int chunkX, int chunkZ) {
        if (PIECES_FIELD == null) return;

        List<StructurePiece> pieces;
        try {
            pieces = (List<StructurePiece>) PIECES_FIELD.get(builder);
        } catch (IllegalAccessException | ClassCastException e) {
            LOGGER.error("[AeroWorld] Не удалось прочитать StructurePiecesBuilder.pieces — фильтр корабля End City пропущен", e);
            return;
        }

        int removed = 0;
        Iterator<StructurePiece> it = pieces.iterator();
        while (it.hasNext()) {
            StructurePiece piece = it.next();
            if (aeroworld$isShipPiece(piece)) {
                it.remove();
                removed++;
            }
        }
        if (removed > 0) {
            LOGGER.info("[AeroWorld] EndCity ship piece(s) removed at chunk=({},{}): count={}", chunkX, chunkZ, removed);
        }
    }
}