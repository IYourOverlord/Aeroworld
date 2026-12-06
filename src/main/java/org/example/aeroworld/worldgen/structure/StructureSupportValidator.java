package org.example.aeroworld.worldgen.structure;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.example.aeroworld.worldgen.cache.ChunkIslandCache;
import org.example.aeroworld.worldgen.layer.HighIslandGenerator;
import org.example.aeroworld.worldgen.layer.Layer1FlatGenerator;
import org.example.aeroworld.worldgen.layer.Layer1TerrainGenerator;
import org.example.aeroworld.worldgen.layer.LowerIslandGenerator;
import org.example.aeroworld.worldgen.layer.UpperIslandGenerator;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

public final class StructureSupportValidator {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final double SURFACE_SUPPORT_THRESHOLD  = 0.70;
    private static final double ISLAND_SUPPORT_THRESHOLD   = 0.65;
    private static final double UNDERGROUND_THRESHOLD      = 0.80;
    private static final int SURFACE_MAX_HEIGHT_DEVIATION   = 6;

    private static final int SAMPLE_STEP = TerrainColumnSampler.SAMPLE_GRID_STEP;
    private static final int MAX_FAILING_LOGGED = 8;

    private static final boolean LOG_ACCEPTED  = true;
    private static final boolean LOG_REJECTED  = true;

    private final Layer1FlatGenerator  layer1;
    private final LowerIslandGenerator layer2;
    private final HighIslandGenerator  layer3;
    private final UpperIslandGenerator layer4;
    private final ChunkIslandCache     sharedChunkCache;

    private final java.util.Map<StructureStart, ValidationResult> validatedCache =
            new java.util.concurrent.ConcurrentHashMap<>();

    public StructureSupportValidator(Layer1FlatGenerator  layer1,
                                     LowerIslandGenerator layer2,
                                     HighIslandGenerator  layer3,
                                     UpperIslandGenerator layer4,
                                     ChunkIslandCache     sharedChunkCache) {
        this.layer1             = layer1;
        this.layer2            = layer2;
        this.layer3            = layer3;
        this.layer4            = layer4;
        this.sharedChunkCache  = sharedChunkCache;
    }


    public interface Layer1HeightSampler {
        int getHeight(int x, int z, net.minecraft.world.level.levelgen.Heightmap.Types type);
    }

    public ValidationResult validate(ResourceLocation structureId, StructureStart start,
                                     Layer1HeightSampler heightSampler) {
        return validate(structureId, start, null, heightSampler);
    }

    public ValidationResult validate(ResourceLocation structureId, StructureStart start,
                                     net.minecraft.world.level.WorldGenLevel realLevel,
                                     Layer1HeightSampler heightSampler) {
        if (start == null || !start.isValid()) {
            return ValidationResult.denied(structureId, StructureCategory.DENY,
                    start != null ? start.getBoundingBox() : BoundingBox.infinite());
        }

        ValidationResult cached = validatedCache.get(start);
        if (cached != null) return cached;

        BoundingBox bounds  = start.getBoundingBox();
        int baseY           = bounds.minY();

        TerrainColumnSampler sampler = new TerrainColumnSampler(layer1, layer2, layer3, layer4, sharedChunkCache, realLevel, heightSampler);

        int cx = (bounds.minX() + bounds.maxX()) / 2;
        int cz = (bounds.minZ() + bounds.maxZ()) / 2;
        int actualLayer = sampler.resolveActualLayer(cx, cz);
        StructureCategory category = StructureCategoryResolver.resolveForActualLayer(structureId, actualLayer);

        if (category == StructureCategory.DENY) {
            logRejection(structureId, bounds, "структура в deny-списке");
            return cacheAndReturn(start, ValidationResult.denied(structureId, category, bounds));
        }

        if (category == StructureCategory.WATER) {
            boolean onIsland = bounds.maxY() >= LowerIslandGenerator.LAYER_MIN_Y;
            if ((actualLayer == 2 || actualLayer == 3 || actualLayer == 4) && onIsland) {
                logRejection(structureId, bounds, "водная структура попала на небесный остров");
                return cacheAndReturn(start, ValidationResult.waterStructure(structureId, bounds));
            }
            return cacheAndReturn(start, ValidationResult.accepted(structureId, StructureCategory.WATER,
                    bounds, 1, 1, 1.0, 1.0));
        }

        if (actualLayer < 0 && StructureCategoryResolver.isVoidGapY(baseY)) {
            logRejection(structureId, bounds,
                    String.format("Y=%d в пустоте между слоями (фактический слой не найден)", baseY));
            return cacheAndReturn(start, ValidationResult.voidGap(structureId, category, bounds));
        }

        ValidationResult result = switch (category) {
            case SURFACE      -> validateSurface(structureId, bounds, soleY(start, bounds), sampler);
            case ISLAND       -> validateIsland(structureId, bounds, sampler);
            case UNDERGROUND  -> validateUnderground(structureId, bounds, sampler);
            case SKY_FLOATING -> validateSkyFloating(structureId, bounds, sampler);
            default           -> validateSurface(structureId, bounds, soleY(start, bounds), sampler);
        };

        if (result.accepted && LOG_ACCEPTED) {
            LOGGER.info("[AeroWorld] Structure accepted: {} {}", structureId, result);
        }
        if (!result.accepted && LOG_REJECTED) {
            LOGGER.info("[AeroWorld] Structure rejected: {} {} actualLayer={}", structureId, result, actualLayer);
            if (!result.failingSamples.isEmpty()) {
                LOGGER.info("[AeroWorld]   failing samples: {}", result.failingSamples);
            }
        }

        return cacheAndReturn(start, result);
    }

    private ValidationResult cacheAndReturn(StructureStart start, ValidationResult result) {
        if (validatedCache.size() > 4096) {
            validatedCache.clear();
        }
        validatedCache.put(start, result);
        return result;
    }


    private ValidationResult validateSurface(ResourceLocation id, BoundingBox bounds, int soleY,
                                             TerrainColumnSampler sampler) {
        int waterCovered = 0;
        int total        = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x += TerrainColumnSampler.SAMPLE_GRID_STEP) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z += TerrainColumnSampler.SAMPLE_GRID_STEP) {
                total++;
                if (sampler.isWaterCoveredAt(x, z, soleY)) waterCovered++;
            }
        }
        if (total > 0 && (double) waterCovered / total > (1.0 - SURFACE_SUPPORT_THRESHOLD)) {
            logRejection(id, bounds,
                    String.format("наземная структура на воде: %d/%d точек залито", waterCovered, total));
            return ValidationResult.insufficientSupport(id, StructureCategory.SURFACE, bounds,
                    total - waterCovered, total,
                    (double) (total - waterCovered) / total, SURFACE_SUPPORT_THRESHOLD, List.of());
        }

        List<SupportSample> unevenSamples = new ArrayList<>();
        int uneven = 0, heightTotal = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x += SAMPLE_STEP) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z += SAMPLE_STEP) {
                heightTotal++;
                int groundY = sampler.groundHeightAt(x, z);
                if (Math.abs(groundY - soleY) > SURFACE_MAX_HEIGHT_DEVIATION) {
                    uneven++;
                    if (unevenSamples.size() < MAX_FAILING_LOGGED) unevenSamples.add(new SupportSample(x, z));
                }
            }
        }
        if (heightTotal > 0 && (double) (heightTotal - uneven) / heightTotal < SURFACE_SUPPORT_THRESHOLD) {
            logRejection(id, bounds,
                    String.format("рельеф под подошвой слишком неровный: %d/%d точек вне допуска ±%d",
                            uneven, heightTotal, SURFACE_MAX_HEIGHT_DEVIATION));
            return ValidationResult.insufficientSupport(id, StructureCategory.SURFACE, bounds,
                    heightTotal - uneven, heightTotal,
                    (double) (heightTotal - uneven) / heightTotal, SURFACE_SUPPORT_THRESHOLD, unevenSamples);
        }

        return sampleSupport(id, StructureCategory.SURFACE, bounds, sampler,
                soleY, SURFACE_SUPPORT_THRESHOLD);
    }

    private static int soleY(StructureStart start, BoundingBox bounds) {
        var pieces = start.getPieces();
        if (pieces == null || pieces.size() < MIN_PIECES_FOR_MEDIAN) return bounds.minY();
        int[] ys = new int[pieces.size()];
        for (int i = 0; i < ys.length; i++) ys[i] = pieces.get(i).getBoundingBox().minY();
        return medianOf(ys);
    }

    private static final int MIN_PIECES_FOR_MEDIAN = 3;

    static int medianOf(int[] ys) {
        int[] copy = ys.clone();
        java.util.Arrays.sort(copy);
        return copy[copy.length / 2];
    }


    private ValidationResult validateIsland(ResourceLocation id, BoundingBox bounds,
                                            TerrainColumnSampler sampler) {
        return sampleSupport(id, StructureCategory.ISLAND, bounds, sampler,
                bounds.minY(), ISLAND_SUPPORT_THRESHOLD);
    }


    private ValidationResult validateUnderground(ResourceLocation id, BoundingBox bounds,
                                                 TerrainColumnSampler sampler) {
        int scanY = (bounds.minY() + bounds.maxY()) / 2;

        if (id.getPath().contains("ancient_city")) {
            return ValidationResult.accepted(id, StructureCategory.UNDERGROUND, bounds, 1, 1, 1.0, UNDERGROUND_THRESHOLD);
        }

        if (scanY > Layer1FlatGenerator.LAYER_MAX_Y) {
            logRejection(id, bounds,
                    String.format("подземная структура выше Layer 1 (Y=%d)", scanY));
            return ValidationResult.insufficientSupport(id, StructureCategory.UNDERGROUND,
                    bounds, 0, 1, 0, UNDERGROUND_THRESHOLD, List.of());
        }

        return sampleSupport(id, StructureCategory.UNDERGROUND, bounds, sampler,
                scanY, UNDERGROUND_THRESHOLD);
    }


    private ValidationResult validateSkyFloating(ResourceLocation id, BoundingBox bounds,
                                                 TerrainColumnSampler sampler) {
        int cx = (bounds.minX() + bounds.maxX()) / 2;
        int cz = (bounds.minZ() + bounds.maxZ()) / 2;

        int nearbyIslands = sampler.countNearbyIslands(cx, cz);
        boolean hasNearby = nearbyIslands >= 1;

        int collisions  = 0;
        int total       = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x += SAMPLE_STEP) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z += SAMPLE_STEP) {
                total++;
                if (sampler.hasCollision(x, z, bounds.minY())) collisions++;
            }
        }
        boolean noColl = collisions == 0;

        boolean accepted  = hasNearby && noColl;
        int supported     = total - collisions;
        double ratio      = total > 0 ? (double) supported / total : 1.0;

        return ValidationResult.skyFloating(id, bounds, accepted,
                nearbyIslands, collisions, supported, total, ratio);
    }


    private ValidationResult sampleSupport(ResourceLocation id,
                                           StructureCategory category,
                                           BoundingBox bounds,
                                           TerrainColumnSampler sampler,
                                           int scanFromY,
                                           double threshold) {
        int supported = 0;
        int total     = 0;
        List<SupportSample> failing = new ArrayList<>();

        for (int x = bounds.minX(); x <= bounds.maxX(); x += SAMPLE_STEP) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z += SAMPLE_STEP) {
                total++;
                if (sampler.hasSolidBelow(x, z, scanFromY)) {
                    supported++;
                } else if (failing.size() < MAX_FAILING_LOGGED) {
                    failing.add(new SupportSample(x, z));
                }
            }
        }

        if (total == 0) {
            int cx = (bounds.minX() + bounds.maxX()) / 2;
            int cz = (bounds.minZ() + bounds.maxZ()) / 2;
            total = 1;
            if (sampler.hasSolidBelow(cx, cz, scanFromY)) {
                supported = 1;
            } else {
                failing.add(new SupportSample(cx, cz));
            }
        }

        double ratio = (double) supported / total;
        boolean ok   = ratio >= threshold;

        if (ok) {
            return ValidationResult.accepted(id, category, bounds,
                    supported, total, ratio, threshold);
        } else {
            return ValidationResult.insufficientSupport(id, category, bounds,
                    supported, total, ratio, threshold, failing);
        }
    }


    public void postPlacementCleanup(net.minecraft.world.level.WorldGenLevel region,
                                     net.minecraft.world.level.chunk.ChunkAccess chunk,
                                     net.minecraft.core.RegistryAccess registryAccess,
                                     Layer1HeightSampler heightSampler) {
        java.util.Map<net.minecraft.world.level.levelgen.structure.Structure, StructureStart> allStarts =
                chunk.getAllStarts();
        if (allStarts.isEmpty()) return;

        net.minecraft.world.level.ChunkPos chunkPos = chunk.getPos();
        BoundingBox chunkBox = new BoundingBox(
                chunkPos.getMinBlockX(), region.getMinBuildHeight(), chunkPos.getMinBlockZ(),
                chunkPos.getMaxBlockX(), region.getMinBuildHeight() + region.getHeight() - 1, chunkPos.getMaxBlockZ());

        allStarts.forEach((structure, start) -> {
            if (start == null || start == StructureStart.INVALID_START || !start.isValid()) return;

            ResourceLocation structureId = registryAccess
                    .registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                    .getKey(structure);
            if (structureId == null) return;

            ValidationResult result = validate(structureId, start, region, heightSampler);
            if (result.accepted) return;

            logRejection(structureId, start.getBoundingBox(),
                    "структура уже построена, но отклонена постфактум — зачистка блоков в чанке");
            eraseStructureInChunk(region, start, chunkBox, heightSampler);
        });
    }

    private void eraseStructureInChunk(net.minecraft.world.level.WorldGenLevel region,
                                       StructureStart start, BoundingBox chunkBox,
                                       Layer1HeightSampler heightSampler) {
        for (var piece : start.getPieces()) {
            BoundingBox pieceBox = piece.getBoundingBox();
            int minX = Math.max(pieceBox.minX(), chunkBox.minX());
            int maxX = Math.min(pieceBox.maxX(), chunkBox.maxX());
            int minY = Math.max(pieceBox.minY(), chunkBox.minY());
            int maxY = Math.min(pieceBox.maxY(), chunkBox.maxY());
            int minZ = Math.max(pieceBox.minZ(), chunkBox.minZ());
            int maxZ = Math.min(pieceBox.maxZ(), chunkBox.maxZ());
            if (minX > maxX || minY > maxY || minZ > maxZ) continue;

            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    int groundY = heightSampler.getHeight(x, z,
                            net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG);
                    for (int y = minY; y <= maxY; y++) {
                        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
                        net.minecraft.world.level.block.state.BlockState replacement =
                                (y <= groundY && y <= Layer1TerrainGenerator.SEA_LEVEL)
                                        ? net.minecraft.world.level.block.Blocks.WATER.defaultBlockState()
                                        : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                        region.setBlock(pos, replacement, 2);
                    }
                }
            }
        }
    }



    private static void logRejection(ResourceLocation id, BoundingBox bounds, String reason) {
        if (LOG_REJECTED) {
            LOGGER.info("[AeroWorld] Structure rejected: {} at {} — {}", id, formatBounds(bounds), reason);
        }
    }

    private static String formatBounds(BoundingBox b) {
        return String.format("[%d,%d,%d]->[%d,%d,%d]",
                b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }
}