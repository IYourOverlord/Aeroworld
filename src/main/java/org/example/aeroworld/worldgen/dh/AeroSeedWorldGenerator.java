package org.example.aeroworld.worldgen.dh;

import com.seibel.distanthorizons.api.enums.EDhApiDetailLevel;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGeneratorReturnType;
import com.seibel.distanthorizons.api.interfaces.override.worldGenerator.IDhApiWorldGenerator;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.data.DhApiChunk;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.seibel.distanthorizons.api.objects.data.IDhApiFullDataSource;
import com.seibel.distanthorizons.core.api.internal.SharedApi;
import com.seibel.distanthorizons.core.config.Config;
import com.seibel.distanthorizons.core.generation.DhWorldGenerator;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.world.AbstractDhWorld;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import org.example.aeroworld.command.GenOptState;
import org.example.aeroworld.config.AeroWorldConfig;
import org.example.aeroworld.worldgen.AeroWorldChunkGenerator;
import org.example.aeroworld.worldgen.biome.AeroBiomeSource;
import org.example.aeroworld.worldgen.cache.Layer1ColumnCache;
import org.example.aeroworld.worldgen.column.AeroColumnModel;
import org.example.aeroworld.worldgen.column.AeroColumnWriter;
import org.example.aeroworld.worldgen.column.SliceVote;
import org.example.aeroworld.worldgen.layer.HighIslandGenerator;
import org.example.aeroworld.worldgen.layer.Layer1TerrainGenerator;
import org.example.aeroworld.worldgen.layer.LowerIslandGenerator;
import org.example.aeroworld.worldgen.layer.UpperIslandGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

public class AeroSeedWorldGenerator implements IDhApiWorldGenerator {

    private static final Logger LOGGER = LoggerFactory.getLogger(AeroSeedWorldGenerator.class);

    private static final int WORLD_HEIGHT = 2096;

    private final AeroWorldChunkGenerator generator;
    private final IDhApiLevelWrapper levelWrapper;
    private final AeroColumnWriter columnWriter;
    private final AeroThroughputLimits throughputLimits;
    private final AeroFastDistantTerrain fastTerrain;
    private final AeroStructureMarkers structureMarkers;

    private volatile DhWorldGenerator realGen;
    private final String dimension;
    private final AeroLeafLedger leafLedger;

    public AeroSeedWorldGenerator(AeroWorldChunkGenerator generator, IDhApiLevelWrapper levelWrapper, ServerLevel serverLevel) {
        this.generator = generator;
        this.levelWrapper = levelWrapper;
        this.dimension = serverLevel.dimension().location().toString();
        AeroLeafLedger ledger = null;
        try {
            Path file = serverLevel.getServer().getWorldPath(LevelResource.ROOT).resolve("data")
                    .resolve("aeroworld_dh_leaves_" + dimension.replaceAll("[^a-z0-9_.-]", "_") + ".bin");
            ledger = new AeroLeafLedger(file);
        } catch (IOException e) {
            LOGGER.error("[AeroWorld DH] Leaf ledger unavailable, hybrid real-chunk phase disabled:", e);
        }
        this.leafLedger = ledger;
        LOGGER.info("[AeroWorld DH] Real-chunk region border = {} (-Daeroworld.dhBorder, default 0), real radius = {} chunks",
                AeroThroughputLimits.WORLD_GEN_BORDER, AeroWorldConfig.DH_REAL_CHUNK_RADIUS.get());
        LOGGER.info("[AeroWorld DH] Level seed for {} = {}", dimension, serverLevel.getSeed());
        LOGGER.info("[AeroWorld DH] JVM flags: verifyBiomes={} dhPoolStats={} dhLeanRing={}", Boolean.getBoolean("aeroworld.verifyBiomes"),
                Boolean.getBoolean("aeroworld.dhPoolStats"), Boolean.getBoolean("aeroworld.dhLeanRing"));
        LOGGER.info("[AeroWorld DH] Real-chunk mode for {}: {} (-Daeroworld.dhTwoPhase, default false)",
                dimension, AeroThroughputLimits.TWO_PHASE ? "two-phase (analytic SURFACE, then DH regeneration)" : "single-phase (real chunks on first request)");
        this.columnWriter = new AeroColumnWriter(levelWrapper);
        this.throughputLimits = new AeroThroughputLimits();
        this.fastTerrain = new AeroFastDistantTerrain(generator.getSettings().dhOverride());
        this.structureMarkers = AeroStructureMarkers.ENABLED ? new AeroStructureMarkers(generator, serverLevel) : null;
    }

    @Override
    public EDhApiWorldGeneratorReturnType getReturnType() {
        return EDhApiWorldGeneratorReturnType.API_DATA_SOURCES;
    }

    @Override
    public boolean runApiValidation() {
        return false;
    }

    @Override
    public byte getLargestDataDetailLevel() {
        return EDhApiDetailLevel.REGION.detailLevel;
    }

    @Override
    public CompletableFuture<Void> generateApiChunks(
            int chunkX, int chunkZ, int genRequestWidth,
            byte detailLevel, EDhApiDistantGeneratorMode mode,
            ExecutorService executor, Consumer<DhApiChunk> resultConsumer) {

        return CompletableFuture.runAsync(() -> {
            try {
                int minY = generator.getMinY();
                int maxY = minY + WORLD_HEIGHT - 1;

                var l1Terrain = generator.getLayer1Terrain();
                var aeroBiomeSource = generator.getAeroBiomeSource();

                var lower = fastTerrain.isLayer2Coarse(detailLevel) ? null : generator.getLowerIslands();
                var high  = fastTerrain.isLayer3Coarse(detailLevel) ? null : generator.getHighIslands();
                var upper = fastTerrain.isLayer4Coarse(detailLevel) ? null : generator.getUpperIslands();

                int endChunkX = chunkX + genRequestWidth;
                int endChunkZ = chunkZ + genRequestWidth;

                Layer1ColumnCache columnCache = l1Terrain != null ? new Layer1ColumnCache() : null;

                for (int cx = chunkX; cx < endChunkX; cx++) {
                    for (int cz = chunkZ; cz < endChunkZ; cz++) {
                        DhApiChunk chunk = DhApiChunk.create(cx, cz, minY, maxY);
                        int baseBlockX = cx << 4;
                        int baseBlockZ = cz << 4;

                        if (columnCache != null) {
                            columnCache.initForChunk(cx, cz, l1Terrain);
                        }

                        for (int lx = 0; lx < 16; lx++) {
                            int bx = baseBlockX + lx;
                            for (int lz = 0; lz < 16; lz++) {
                                int bz = baseBlockZ + lz;

                                List<AeroColumnModel.Span> spans = AeroColumnModel.buildSpans(
                                        bx, bz, minY, maxY,
                                        l1Terrain, lower, high, upper,
                                        aeroBiomeSource, true, columnCache
                                );

                                List<DhApiTerrainDataPoint> points = columnWriter.toDataPoints(spans, minY, maxY);
                                chunk.setDataPoints(lx, lz, points);
                            }
                        }

                        resultConsumer.accept(chunk);
                        throughputLimits.recordChunksGenerated(1);
                    }
                }
            } catch (Throwable t) {
                LOGGER.error("Failed to generate DH API chunks at chunk ({}, {}), width {}:",
                        chunkX, chunkZ, genRequestWidth, t);
            }
        }, executor);
    }

    @Override
    public CompletableFuture<Void> generateLod(
            int chunkPosMinX, int chunkPosMinZ, int lodPosX, int lodPosZ,
            byte detailLevel, IDhApiFullDataSource pooledFullDataSource,
            EDhApiDistantGeneratorMode mode, ExecutorService executor,
            Consumer<IDhApiFullDataSource> resultConsumer) {
        GenOptState.dhTaskStarted();
        try {
            CompletableFuture<Void> future = generateLodImpl(chunkPosMinX, chunkPosMinZ, lodPosX, lodPosZ, detailLevel,
                    pooledFullDataSource, mode, executor, resultConsumer);
            future.whenComplete((v, t) -> GenOptState.dhTaskDone());
            return future;
        } catch (Throwable t) {
            GenOptState.dhTaskDone();
            throw t;
        }
    }

    private CompletableFuture<Void> generateLodImpl(
            int chunkPosMinX, int chunkPosMinZ, int lodPosX, int lodPosZ,
            byte detailLevel, IDhApiFullDataSource pooledFullDataSource,
            EDhApiDistantGeneratorMode mode, ExecutorService executor,
            Consumer<IDhApiFullDataSource> resultConsumer) {

        long leafKey = AeroLeafLedger.key(lodPosX, lodPosZ);
        boolean hybridLeaf = false;
        if (detailLevel == 0 && leafLedger != null && mode != EDhApiDistantGeneratorMode.PRE_EXISTING_ONLY
                && Config.Common.WorldGenerator.generatorPlan.get().chunkGenEnabled) {
            int radiusBlocks = AeroWorldConfig.DH_REAL_CHUNK_RADIUS.get() << 4;
            hybridLeaf = radiusBlocks > 0
                    && AeroPlayerAnchors.isWithin(dimension, (chunkPosMinX << 4) + 32, (chunkPosMinZ << 4) + 32, radiusBlocks + 32);
        }
        if (hybridLeaf && !AeroThroughputLimits.TWO_PHASE) {
            DhWorldGenerator real = realGenerator();
            if (real == null) {
                hybridLeaf = false;
            } else {
                CompletableFuture<Void> realLeaf = throughputLimits.startRealLeaf(AeroThroughputLimits.REAL_LEAF_CAP,
                        () -> real.generateLod(chunkPosMinX, chunkPosMinZ, lodPosX, lodPosZ, detailLevel,
                                pooledFullDataSource, mode, executor, resultConsumer));
                if (realLeaf != null) return realLeaf;
            }
        }
        if (hybridLeaf && AeroThroughputLimits.TWO_PHASE && leafLedger.contains(leafKey)) {
            DhWorldGenerator real = realGenerator();
            if (real != null) {
                return throughputLimits.trackRealLeaf(real.generateLod(chunkPosMinX, chunkPosMinZ, lodPosX, lodPosZ, detailLevel,
                        pooledFullDataSource, mode, executor, resultConsumer));
            }
            hybridLeaf = false;
        }
        final boolean phaseOne = hybridLeaf;
        final long submitNs = System.nanoTime();
        final long[] bodyNs = new long[1];

        return CompletableFuture.runAsync(() -> {
            long taskStartNs = System.nanoTime();
            try {
                int minY = generator.getMinY();
                int maxY = minY + WORLD_HEIGHT - 1;

                var l1Terrain = generator.getLayer1Terrain();
                var aeroBiomeSource = generator.getAeroBiomeSource();

                var lower = fastTerrain.isLayer2Coarse(detailLevel) ? null : generator.getLowerIslands();
                var high  = fastTerrain.isLayer3Coarse(detailLevel) ? null : generator.getHighIslands();
                var upper = fastTerrain.isLayer4Coarse(detailLevel) ? null : generator.getUpperIslands();

                int width = pooledFullDataSource.getWidthInDataColumns();
                int step = 1 << detailLevel;
                EDhApiWorldGenerationStep genStep = (detailLevel > 0 || phaseOne)
                        ? EDhApiWorldGenerationStep.SURFACE : EDhApiWorldGenerationStep.FEATURES;
                int baseBlockX = chunkPosMinX << 4;
                int baseBlockZ = chunkPosMinZ << 4;

                Layer1ColumnCache columnCache = (step == 1 && l1Terrain != null) ? new Layer1ColumnCache() : null;

                var markers = structureMarkers != null && detailLevel <= AeroStructureMarkers.MAX_DETAIL
                        ? structureMarkers.forSection(baseBlockX, baseBlockZ, width, step) : Map.<Integer, AeroStructureMarkers.Placed>of();

                for (int relX = 0; relX < width; relX++) {
                    int bx = baseBlockX + relX * step;
                    for (int relZ = 0; relZ < width; relZ++) {
                        int bz = baseBlockZ + relZ * step;

                        List<AeroColumnModel.Span> spans;
                        if (step > 1) {
                            int subsamples = AeroFastDistantTerrain.subsamplesForDetailLevel(detailLevel);
                            spans = buildDominantSpans(bx, bz, step, subsamples, minY, maxY, l1Terrain, lower, high, upper, aeroBiomeSource);
                        } else {
                            if (columnCache != null) {
                                columnCache.initForChunk(bx >> 4, bz >> 4, l1Terrain);
                            }
                            spans = AeroColumnModel.buildSpans(
                                    bx, bz, minY, maxY,
                                    l1Terrain, lower, high, upper,
                                    aeroBiomeSource, true, columnCache
                            );
                        }

                        AeroStructureMarkers.Placed marker = markers.get(relX * width + relZ);
                        if (marker != null) spans = AeroStructureMarkers.apply(spans, marker, maxY);

                        List<DhApiTerrainDataPoint> points = columnWriter.toDataPoints(spans, minY, maxY, minY);
                        pooledFullDataSource.setApiDataPointColumn(relX, relZ, genStep, points);
                    }
                }

                resultConsumer.accept(pooledFullDataSource);
                if (phaseOne && AeroThroughputLimits.TWO_PHASE) leafLedger.add(leafKey);
                int footprintChunks = (width * step) >> 4;
                throughputLimits.recordAnalyticTask(detailLevel, System.nanoTime() - taskStartNs);
                throughputLimits.recordChunksGenerated(footprintChunks * footprintChunks);
            } catch (Throwable t) {
                LOGGER.error("Failed to generate DH LOD data at chunk ({}, {}), detailLevel {}:",
                        chunkPosMinX, chunkPosMinZ, detailLevel, t);
            } finally {
                bodyNs[0] = System.nanoTime() - taskStartNs;
            }
        }, throughputLimits.timedExecutor(executor, detailLevel, submitNs, bodyNs));
    }

    private static final int GROUND_QUANTUM_MIN_STEP = 16;
    private static final int GROUND_QUANTUM = 2;

    public static List<AeroColumnModel.Span> buildDominantSpans(
            int bx, int bz, int step, int subsamples, int minY, int maxY,
            Layer1TerrainGenerator l1Terrain, LowerIslandGenerator lower, HighIslandGenerator high,
            UpperIslandGenerator upper, AeroBiomeSource aeroBiomeSource) {

        int n = Math.max(1, Math.min(subsamples, step));
        List<List<SliceVote.Seg<AeroColumnModel.Span>>> cols = new ArrayList<>(n * n);
        for (int i = 0; i < n; i++) {
            int sx = bx + ((2 * i + 1) * step) / (2 * n);
            for (int j = 0; j < n; j++) {
                int sz = bz + ((2 * j + 1) * step) / (2 * n);
                List<AeroColumnModel.Span> spans = AeroColumnModel.buildSpans(
                        sx, sz, minY, maxY, l1Terrain, lower, high, upper, aeroBiomeSource, true, null);
                List<SliceVote.Seg<AeroColumnModel.Span>> col = new ArrayList<>(spans.size());
                for (AeroColumnModel.Span sp : spans) {
                    col.add(new SliceVote.Seg<>(sp.bottomY(), sp.topY() + 1, sp));
                }
                cols.add(col);
            }
        }

        List<SliceVote.Seg<AeroColumnModel.Span>> voted =
                SliceVote.vote(cols, AeroColumnModel.Span::state, sp -> sp.state().isAir(), Layer1TerrainGenerator.MAX_Y + 1);
        java.util.function.Predicate<AeroColumnModel.Span> fluid =
                sp -> sp.state().is(net.minecraft.world.level.block.Blocks.WATER) || sp.state().is(net.minecraft.world.level.block.Blocks.ICE);
        if (step >= GROUND_QUANTUM_MIN_STEP) {
            voted = SliceVote.quantizeTop(voted, Layer1TerrainGenerator.MAX_Y + 1, Layer1TerrainGenerator.SEA_LEVEL, GROUND_QUANTUM, fluid);
            voted = SliceVote.unifyGround(cols, voted, Layer1TerrainGenerator.MAX_Y + 1, Layer1TerrainGenerator.SEA_LEVEL,
                    AeroColumnModel.Span::state, fluid);
        }
        List<AeroColumnModel.Span> out = new ArrayList<>(voted.size());
        for (SliceVote.Seg<AeroColumnModel.Span> seg : voted) {
            AeroColumnModel.Span sp = seg.value();
            out.add(new AeroColumnModel.Span(seg.bottom(), seg.top() - 1, sp.state(), sp.biomeName(), sp.biomeHolder()));
        }
        return out;
    }

    private DhWorldGenerator realGenerator() {
        DhWorldGenerator real = realGen;
        if (real != null) return real;
        synchronized (this) {
            if (realGen == null) {
                AbstractDhWorld world = SharedApi.getAbstractDhWorld();
                if (world != null && levelWrapper instanceof ILevelWrapper wrapper
                        && world.getLevel(wrapper) instanceof IDhServerLevel serverLevel) {
                    realGen = new DhWorldGenerator(serverLevel);
                }
            }
            return realGen;
        }
    }

    @Override
    public void preGeneratorTaskStart() {
        throughputLimits.onTaskStart();
        DhWorldGenerator real = realGen;
        if (real != null) real.preGeneratorTaskStart();
    }

    @Override
    public void close() {
        DhWorldGenerator real = realGen;
        if (real != null) real.close();
        if (leafLedger != null) leafLedger.close();
        LOGGER.info("[AeroWorld DH SeedGen] Closed generator for level: {}", levelWrapper.getDimensionName());
    }

    public AeroWorldChunkGenerator getGenerator() { return generator; }
    public IDhApiLevelWrapper getLevelWrapper() { return levelWrapper; }
    public AeroThroughputLimits getThroughputLimits() { return throughputLimits; }
    public AeroFastDistantTerrain getFastTerrain() { return fastTerrain; }
}