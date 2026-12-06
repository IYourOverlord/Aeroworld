package org.example.aeroworld.worldgen.layer;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.example.aeroworld.worldgen.AeroWorldChunkGenerator;
import org.example.aeroworld.worldgen.biome.AeroBiomeSource;
import org.example.aeroworld.worldgen.cache.Layer1ColumnCache;
import org.example.aeroworld.worldgen.noise.AeroNoise;
import org.example.aeroworld.worldgen.util.ChunkWriter;

import org.slf4j.Logger;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

public class Layer1TerrainGenerator {

    public static final int SEA_LEVEL = 0;
    public static final int MIN_Y = -64;
    public static final int MAX_Y = 300;
    public static final int BEDROCK_LAYERS = 5;

    private static final BlockState BS_BEDROCK = Blocks.BEDROCK.defaultBlockState();
    private static final BlockState BS_DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
    private static final BlockState BS_STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState BS_WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState BS_GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState BS_DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState BS_SAND = Blocks.SAND.defaultBlockState();
    private static final BlockState BS_SANDSTONE = Blocks.SANDSTONE.defaultBlockState();
    private static final BlockState BS_RED_SAND = Blocks.RED_SAND.defaultBlockState();
    private static final BlockState BS_TERRACOTTA = Blocks.TERRACOTTA.defaultBlockState();
    private static final BlockState BS_GRAVEL = Blocks.GRAVEL.defaultBlockState();
    private static final BlockState BS_SNOW_BLOCK = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState BS_ICE = Blocks.ICE.defaultBlockState();
    private static final BlockState BS_PODZOL = Blocks.PODZOL.defaultBlockState();
    private static final BlockState BS_FARMLAND = Blocks.FARMLAND.defaultBlockState()
            .setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7);
    public static final BlockState BS_WHEAT = Blocks.WHEAT.defaultBlockState()
            .setValue(net.minecraft.world.level.block.CropBlock.AGE, 7);
    private static final BlockState BS_CALCITE = Blocks.CALCITE.defaultBlockState();
    private static final BlockState BS_BASALT = Blocks.BASALT.defaultBlockState();
    private static final BlockState BS_BLACKSTONE = Blocks.BLACKSTONE.defaultBlockState();
    private static final BlockState BS_TUFF = Blocks.TUFF.defaultBlockState();
    private static final BlockState BS_ANDESITE = Blocks.ANDESITE.defaultBlockState();

    private static final BlockState BS_ORANGE_TERRACOTTA = Blocks.ORANGE_TERRACOTTA.defaultBlockState();
    private static final BlockState BS_YELLOW_TERRACOTTA = Blocks.YELLOW_TERRACOTTA.defaultBlockState();
    private static final BlockState BS_BROWN_TERRACOTTA = Blocks.BROWN_TERRACOTTA.defaultBlockState();
    private static final BlockState BS_WHITE_TERRACOTTA = Blocks.WHITE_TERRACOTTA.defaultBlockState();
    private static final BlockState BS_LIGHT_GRAY_TERRACOTTA = Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState();
    private static final BlockState BS_RED_TERRACOTTA = Blocks.RED_TERRACOTTA.defaultBlockState();

    private static final int BADLANDS_DEPTH = 15;

    private static final BlockState[] BADLANDS_BANDS = {
            BS_TERRACOTTA,            BS_TERRACOTTA,
            BS_ORANGE_TERRACOTTA,     BS_ORANGE_TERRACOTTA,
            BS_TERRACOTTA,            BS_YELLOW_TERRACOTTA,
            BS_YELLOW_TERRACOTTA,     BS_TERRACOTTA,
            BS_LIGHT_GRAY_TERRACOTTA, BS_TERRACOTTA,
            BS_WHITE_TERRACOTTA,      BS_WHITE_TERRACOTTA,
            BS_BROWN_TERRACOTTA,      BS_BROWN_TERRACOTTA,
            BS_TERRACOTTA,            BS_RED_TERRACOTTA,
            BS_TERRACOTTA,            BS_ORANGE_TERRACOTTA,
            BS_TERRACOTTA,            BS_TERRACOTTA,
            BS_ORANGE_TERRACOTTA,     BS_TERRACOTTA,
            BS_YELLOW_TERRACOTTA,     BS_TERRACOTTA,
            BS_LIGHT_GRAY_TERRACOTTA, BS_TERRACOTTA,
            BS_WHITE_TERRACOTTA,      BS_TERRACOTTA,
            BS_BROWN_TERRACOTTA,      BS_TERRACOTTA,
            BS_RED_TERRACOTTA,        BS_TERRACOTTA,
    };

    private static final BlockState[] STONY_BANDS = {
            BS_STONE,    BS_STONE,    BS_STONE,    BS_CALCITE,
            BS_STONE,    BS_STONE,    BS_TUFF,     BS_STONE,
            BS_CALCITE,  BS_STONE,    BS_STONE,    BS_STONE,
            BS_TUFF,     BS_STONE,    BS_STONE,    BS_STONE,
    };

    private static final BlockState[] STRATA_BANDS = {
            BS_STONE,    BS_STONE,    BS_ANDESITE, BS_TUFF,
            BS_STONE,    BS_BASALT,   BS_STONE,    BS_ANDESITE,
            BS_ANDESITE, BS_STONE,    BS_TUFF,     BS_STONE,
            BS_BASALT,   BS_STONE,    BS_ANDESITE, BS_STONE,
    };

    public static BlockState getBadlandsBand(int y) {
        return BADLANDS_BANDS[(y & 0x7FFF_FFFF) % BADLANDS_BANDS.length];
    }

    public static BlockState getStoneskyBand(int y) {
        return STONY_BANDS[(y & 0x7FFF_FFFF) % STONY_BANDS.length];
    }

    public static BlockState getStrataBand(int y) {
        return STRATA_BANDS[(y & 0x7FFF_FFFF) % STRATA_BANDS.length];
    }

    private static final BlockState BS_SEAGRASS = Blocks.SEAGRASS.defaultBlockState();
    private static final BlockState BS_KELP_PLANT = Blocks.KELP_PLANT.defaultBlockState();
    private static final BlockState BS_KELP = Blocks.KELP.defaultBlockState();

    private static final BlockState[] BS_CORAL_BLOCKS = {
            Blocks.TUBE_CORAL_BLOCK.defaultBlockState(),
            Blocks.BRAIN_CORAL_BLOCK.defaultBlockState(),
            Blocks.BUBBLE_CORAL_BLOCK.defaultBlockState(),
            Blocks.FIRE_CORAL_BLOCK.defaultBlockState(),
            Blocks.HORN_CORAL_BLOCK.defaultBlockState()
    };

    private static final BlockState[] BS_CORALS = {
            Blocks.TUBE_CORAL.defaultBlockState(),
            Blocks.BRAIN_CORAL.defaultBlockState(),
            Blocks.BUBBLE_CORAL.defaultBlockState(),
            Blocks.FIRE_CORAL.defaultBlockState(),
            Blocks.HORN_CORAL.defaultBlockState()
    };

    private static final BlockState[] BS_CORAL_FANS = {
            Blocks.TUBE_CORAL_FAN.defaultBlockState(),
            Blocks.BRAIN_CORAL_FAN.defaultBlockState(),
            Blocks.BUBBLE_CORAL_FAN.defaultBlockState(),
            Blocks.FIRE_CORAL_FAN.defaultBlockState(),
            Blocks.HORN_CORAL_FAN.defaultBlockState()
    };

    public static final int DEEP_LAKE_FLOOR_Y = -50;
    private static final double VALLEY_BASE_Y = 8.0;
    private static final double VALLEY_MIN_ALLOW = 0.15;
    private static final double DEEP_LAKE_BIOME_THRESHOLD = 0.5;
    private static final int DEEP_LAKE_MIN_DEPTH = 15;

    public static final int CAVE_BOTTOM_Y = -50;
    public static final int CAVE_TOP_Y = -25;
    private static final double CAVE_MID_Y = (CAVE_TOP_Y + CAVE_BOTTOM_Y) / 2.0;

    public static final int LUSH_NONE = Short.MIN_VALUE;
    public static final int LUSH_MIN_SURFACE = 36;
    public static final int LUSH_CRUST = 2;
    public static final int LUSH_FLOOR_BASE = 12;
    public static final int LUSH_FLOOR_RANGE = 9;
    public static final int LUSH_WATER_Y = 15;
    private static final int LUSH_VINE_MAX = 9;

    private static final BlockState BS_MOSS_BLOCK = Blocks.MOSS_BLOCK.defaultBlockState();
    private static final BlockState BS_CLAY = Blocks.CLAY.defaultBlockState();
    private static final BlockState BS_MOSS_CARPET = Blocks.MOSS_CARPET.defaultBlockState();
    private static final BlockState BS_SHORT_GRASS = Blocks.SHORT_GRASS.defaultBlockState();
    private static final BlockState BS_TALL_GRASS_LOWER = Blocks.TALL_GRASS.defaultBlockState();
    private static final BlockState BS_TALL_GRASS_UPPER = Blocks.TALL_GRASS.defaultBlockState()
            .setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
    private static final BlockState BS_AZALEA = Blocks.AZALEA.defaultBlockState();
    private static final BlockState BS_FLOWERING_AZALEA = Blocks.FLOWERING_AZALEA.defaultBlockState();
    private static final BlockState BS_LILY_PAD = Blocks.LILY_PAD.defaultBlockState();
    private static final BlockState BS_GLOW_LICHEN_FLOOR = Blocks.GLOW_LICHEN.defaultBlockState()
            .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
    public static final BlockState BS_VINE_PLANT_BERRIES = Blocks.CAVE_VINES_PLANT.defaultBlockState()
            .setValue(BlockStateProperties.BERRIES, true);
    private static final BlockState BS_VINE_PLANT_BARE = Blocks.CAVE_VINES_PLANT.defaultBlockState()
            .setValue(BlockStateProperties.BERRIES, false);
    private static final BlockState BS_VINE_HEAD_BERRIES = Blocks.CAVE_VINES.defaultBlockState()
            .setValue(BlockStateProperties.BERRIES, true)
            .setValue(BlockStateProperties.AGE_25, 25);

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int CENOTE_CELL = 512;
    private static final int CENOTE_MARGIN = 32;
    private static final double CENOTE_CHANCE = 1;
    private static final int CENOTE_RADIUS_MIN = 9;
    private static final int CENOTE_RADIUS_RANGE = 5;
    private static final int CENOTE_MIN_RIM = 2;
    private static final int CENOTE_MAX_SPREAD = 1;
    private static final int CENOTE_FLOOR_MIN = CAVE_TOP_Y + 4;
    private static final int CENOTE_TRIES = 64;
    private static final int CENOTE_PILLAR = 5;
    private static final int CENOTE_CACHE_LIMIT = 4096;
    private static final double CENOTE_PICKLE_CHANCE = 0.08;
    private static final double CENOTE_SEAGRASS_CHANCE = 0.30;
    private static final double CENOTE_DRIPSTONE_CHANCE = 0.25;
    private static final BlockState BS_SEA_PICKLE = Blocks.SEA_PICKLE.defaultBlockState();

    private final long seed;
    private final AeroNoise continentNoise;
    private final AeroNoise erosionNoise;
    private final AeroNoise heightNoise;
    private final AeroNoise detailNoise;
    private final AeroNoise caveCeilingNoise;
    private final AeroNoise caveFloorNoise;
    private final AeroNoise caveLushNoise;
    private final AeroNoise lushFloorNoise;
    private final AeroNoise lushVineNoise;
    private final AeroNoise cenoteTempNoise;
    private final AeroNoise cenoteHumidNoise;
    private final ConcurrentHashMap<Long, AeroCenote> cenotes = new ConcurrentHashMap<>();
    private final AeroNoise oceanVegNoise;
    private final AeroNoise coralNoise;
    private final AeroNoise ridgeNoise;
    private final AeroNoise riverNoise;
    private final AeroNoise plateauNoise;
    private final AeroNoise plainsNoise;
    private final AeroNoise wheatNoise;
    private final AeroRiverNetwork rivers;

    public Layer1TerrainGenerator(long seed) {
        this.seed = seed;
        this.continentNoise   = new AeroNoise(seed ^ 0x1A2B3C4DL);
        this.erosionNoise     = new AeroNoise(seed ^ 0x5E6F7A8BL);
        this.heightNoise      = new AeroNoise(seed ^ 0x9C0D1E2FL);
        this.detailNoise      = new AeroNoise(seed ^ 0x33445566L);
        this.caveCeilingNoise = new AeroNoise(seed ^ 0xBBCCDDEEL);
        this.caveFloorNoise   = new AeroNoise(seed ^ 0x13579BDFL);
        this.caveLushNoise    = new AeroNoise(seed ^ 0x2468ACE0L);
        this.lushFloorNoise   = new AeroNoise(seed ^ 0x6D2B79F5L);
        this.lushVineNoise    = new AeroNoise(seed ^ 0x3C6EF372L);
        long biomeSeed = AeroWorldChunkGenerator.BIOME_SYNC ? seed : AeroBiomeSource.DEFAULT_SEED;
        this.cenoteTempNoise  = new AeroNoise(biomeSeed ^ AeroBiomeSource.TEMP_SALT);
        this.cenoteHumidNoise = new AeroNoise(biomeSeed ^ AeroBiomeSource.HUMID_SALT);
        this.oceanVegNoise    = new AeroNoise(seed ^ 0x44556677L);
        this.coralNoise       = new AeroNoise(seed ^ 0x8899AABBL);
        this.ridgeNoise       = new AeroNoise(seed ^ 0x71D63A4BL);
        this.riverNoise       = new AeroNoise(seed ^ 0x4E9B17C3L);
        this.plateauNoise     = new AeroNoise(seed ^ 0x6A3F52D1L);
        this.plainsNoise      = new AeroNoise(seed ^ 0x7B1D2E9FL);
        this.wheatNoise       = new AeroNoise(seed ^ 0x2C8E4A67L);
        this.rivers           = new AeroRiverNetwork(seed, this::getContinentality);
    }

    public long getSeed() {
        return seed;
    }

    private final ThreadLocal<Layer1ColumnCache[]> columnCache =
            ThreadLocal.withInitial(() -> new Layer1ColumnCache[16]);

    public Layer1ColumnCache getColumnCache(int chunkX, int chunkZ) {
        Layer1ColumnCache[] ring = columnCache.get();
        int slot = ((chunkX & 3) << 2) | (chunkZ & 3);
        Layer1ColumnCache cache = ring[slot];
        if (cache == null) cache = ring[slot] = new Layer1ColumnCache();
        cache.initForChunk(chunkX, chunkZ, this);
        return cache;
    }

    public int computeCaveTop(int wx, int wz) {
        double ceilingOffset = caveCeilingNoise.noise2D(wx * 0.03, wz * 0.03) * 2.0;
        return (int) Math.round(CAVE_TOP_Y + ceilingOffset);
    }

    public int computeCaveBottom(int wx, int wz) {
        double floorHills = caveFloorNoise.fbm2D(wx * 0.015, wz * 0.015, 4, 2.0, 0.5) * 14.0;
        double floorDetail = caveFloorNoise.noise2D(wx * 0.08, wz * 0.08) * 3.0;
        int bottom = (int) Math.round(CAVE_BOTTOM_Y + floorHills + floorDetail);
        return Math.min(bottom, (int) Math.floor(CAVE_MID_Y - 3));
    }

    public AeroCenote cenoteAt(int wx, int wz) {
        int gx = Math.floorDiv(wx, CENOTE_CELL);
        int gz = Math.floorDiv(wz, CENOTE_CELL);
        long key = ((long) gx << 32) ^ (gz & 0xFFFFFFFFL);
        AeroCenote c = cenotes.get(key);
        if (c == null) {
            if (cenotes.size() > CENOTE_CACHE_LIMIT) cenotes.clear();
            c = computeCenote(gx, gz);
            cenotes.put(key, c);
        }
        return c;
    }

    public AeroCenote.Column cenoteColumn(int wx, int wz) {
        return cenoteAt(wx, wz).column(wx, wz);
    }

    public boolean cenoteBuffer(int wx, int wz) {
        AeroCenote c = cenoteAt(wx, wz);
        if (c.radius() == 0) return false;
        int dx = wx - c.cx(), dz = wz - c.cz();
        int reach = c.radius() + CENOTE_PILLAR;
        return dx * dx + dz * dz <= reach * reach;
    }

    private AeroCenote withWaterSpot(AeroCenote c, long h) {
        int open = (int) Math.ceil(Math.sqrt(c.openingRadius2()));
        double a0 = ((h >>> 11) & 0xFFFF) / 65536.0 * 2 * Math.PI;
        for (int k = 0; k < 8; k++) {
            double a = a0 + k * Math.PI / 4;
            for (int d = open; d <= open + 4; d++) {
                int sx = c.cx() + (int) Math.round(Math.cos(a) * d), sz = c.cz() + (int) Math.round(Math.sin(a) * d);
                AeroCenote.Column col = c.column(sx, sz);
                if (col == null || col.airHi() >= getHeight(sx, sz)) continue;
                if (isCenoteHole(c, sx + 1, sz) || isCenoteHole(c, sx - 1, sz)
                        || isCenoteHole(c, sx, sz + 1) || isCenoteHole(c, sx, sz - 1)) return c.withSpot(sx, sz);
            }
        }
        return c;
    }

    private boolean isCenoteHole(AeroCenote c, int wx, int wz) {
        AeroCenote.Column col = c.column(wx, wz);
        return col != null && col.airHi() >= getHeight(wx, wz);
    }

    private AeroCenote computeCenote(int gx, int gz) {
        long h = lushHash(gx, gz, 0x0CE07E01L);
        if (((h >>> 11) & 0xFFFF) / 65536.0 >= CENOTE_CHANCE) return AeroCenote.ABSENT;
        int span = CENOTE_CELL - 2 * CENOTE_MARGIN;
        for (int i = 0; i < CENOTE_TRIES; i++) {
            long h1 = lushHash(gx, gz, 0x7E57A000L + i);
            long h2 = lushHash(gz, gx, 0x5A17B0C3L + i);
            int cx = gx * CENOTE_CELL + CENOTE_MARGIN + (int) (((h1 >>> 27) & 0xFFFF) % span);
            int cz = gz * CENOTE_CELL + CENOTE_MARGIN + (int) (((h2 >>> 27) & 0xFFFF) % span);
            int r = CENOTE_RADIUS_MIN + (int) (((h2 >>> 43) & 0xFFFF) % CENOTE_RADIUS_RANGE);
            if (!isJungle(cx, cz)) continue;
            AeroCenote probe = new AeroCenote(cx, cz, r, 0);
            int opening = (int) Math.ceil(Math.sqrt(probe.openingRadius2()));
            int min = getHeight(cx, cz), max = min;
            for (int k = 0; k < 16; k++) {
                double a = k * Math.PI / 4.0;
                int ring = k < 8 ? opening : r + 2;
                int y = getHeight(cx + (int) Math.round(Math.cos(a) * ring), cz + (int) Math.round(Math.sin(a) * ring));
                min = Math.min(min, y);
                max = Math.max(max, y);
            }
            if (min < CENOTE_MIN_RIM || max - min > CENOTE_MAX_SPREAD) continue;
            int waterY = max - probe.cutHeight();
            if (waterY - r < CENOTE_FLOOR_MIN) continue;
            LOGGER.info("[Cenote] cell ({},{}) accepted on try {}: centre ({},{}) r={} waterY={} rimMin={} rimMax={}",
                    gx, gz, i, cx, cz, r, waterY, min, max);
            return withWaterSpot(new AeroCenote(cx, cz, r, waterY), lushHash(gx, gz, 0x5B07A1EL));
        }
        return AeroCenote.ABSENT;
    }

    private boolean isJungle(int wx, int wz) {
        double qx = (wx >> 2) << 2;
        double qz = (wz >> 2) << 2;
        double temp = AeroBiomeSource.temperature(cenoteTempNoise, qx, qz);
        double humid = AeroBiomeSource.humidity(cenoteHumidNoise, qx, qz);
        var overlay = AeroWorldChunkGenerator.BIOME_SYNC ? null : AeroBiomeSource.OVERLAY;
        return "jungle".equals(AeroBiomeSource.resolveFieldBiomeAt(this, overlay, qx, qz, temp, humid));
    }

    public static int lushAirTopFromMin(int minSurface) {
        return minSurface >= LUSH_MIN_SURFACE ? minSurface - LUSH_CRUST - 1 : LUSH_NONE;
    }

    public int lushAirTop(int wx, int wz, int surfaceY) {
        if (surfaceY < LUSH_MIN_SURFACE || cenoteBuffer(wx, wz)) return LUSH_NONE;
        int m = surfaceY;
        m = Math.min(m, getHeight(wx - 1, wz));
        if (m < LUSH_MIN_SURFACE) return LUSH_NONE;
        m = Math.min(m, getHeight(wx + 1, wz));
        if (m < LUSH_MIN_SURFACE) return LUSH_NONE;
        m = Math.min(m, getHeight(wx, wz - 1));
        if (m < LUSH_MIN_SURFACE) return LUSH_NONE;
        m = Math.min(m, getHeight(wx, wz + 1));
        return lushAirTopFromMin(m);
    }

    public int lushFloorY(int wx, int wz) {
        double n = lushFloorNoise.fbm2D(wx * 0.022, wz * 0.022, 3, 2.0, 0.5);
        double t = Math.max(0.0, Math.min(0.999, 0.5 + n * 1.1));
        return LUSH_FLOOR_BASE + (int) (t * LUSH_FLOOR_RANGE);
    }

    public static boolean lushIsWet(int floorY) {
        return floorY < LUSH_WATER_Y;
    }

    public int lushVineLength(int wx, int wz, int airTop, int floorY) {
        int room = airTop - Math.max(floorY, LUSH_WATER_Y) - 1;
        if (room <= 0) return 0;
        double density = 0.28 + 0.42 * Math.max(0.0, Math.min(1.0, 0.5 + lushVineNoise.noise2D(wx * 0.06, wz * 0.06)));
        long h = lushHash(wx, wz, 0x51ED270BL);
        if (((h >>> 11) & 0xFFFF) / 65536.0 >= density) return 0;
        int len = 1 + (int) (((h >>> 29) & 0xFFFF) % LUSH_VINE_MAX);
        return Math.min(len, room);
    }

    private long lushHash(int wx, int wz, long salt) {
        long h = seed ^ salt;
        h ^= wx * 0x9E3779B97F4A7C15L;
        h = Long.rotateLeft(h, 27) * 0xBF58476D1CE4E5B9L;
        h ^= wz * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        return h;
    }

    public boolean isCaveAir(int wx, int y, int wz, int surfaceY) {
        if (surfaceY < SEA_LEVEL) return false;
        return y >= computeCaveBottom(wx, wz) && y <= computeCaveTop(wx, wz);
    }

    public double getPlainsMask(double wx, double wz) {
        return PlainsLand.mask(plainsNoise, wx, wz);
    }

    public boolean isWheatField(double wx, double wz) {
        return PlainsLand.wheat(wheatNoise, wx, wz);
    }

    public double getContinentality(double wx, double wz) {
        return continentality(wx, wz, getPlainsMask(wx, wz));
    }

    public double getErosion(double wx, double wz) {
        return erosion(wx, wz, getPlainsMask(wx, wz));
    }

    private double continentality(double wx, double wz, double plains) {
        return PlainsLand.lift(continentNoise.fbm2D(wx * 0.0008, wz * 0.0008, 4, 2.0, 0.5), PlainsLand.CONT, plains);
    }

    private double erosion(double wx, double wz, double plains) {
        return PlainsLand.lift(erosionNoise.fbm2D(wx * 0.0015, wz * 0.0015, 3, 2.0, 0.5), PlainsLand.EROSION, plains);
    }

    public int getHeight(int wx, int wz) {
        return height(wx, wz, true, null);
    }

    public int getHeight(int wx, int wz, boolean[] plateauOut) {
        return height(wx, wz, true, plateauOut);
    }

    public int getHeightNoBridge(int wx, int wz) {
        return height(wx, wz, false, null);
    }

    private int height(int wx, int wz, boolean bridges, boolean[] plateauOut) {
        double plains = getPlainsMask(wx, wz);
        double continentality = continentality(wx, wz, plains);
        double erosion = erosion(wx, wz, plains);
        double macro = heightNoise.fbm2D(wx * 0.003, wz * 0.003, 5, 2.0, 0.5);
        double detail = detailNoise.noise2D(wx * 0.02, wz * 0.02);

        double deepOcean = -47.0 + macro * 3.0 + detail * 0.75;
        double shelf = -8.0 + macro * 2.5 + detail;
        double beach = 2.0 + macro * 1.5 + detail;

        double continentalRise = smoothstep(0.0, 0.70, continentality) * 11.0;
        double mountainness = smoothstep(0.0, 0.55, -erosion);

        double ridged = ridgedMultifractal(heightNoise, wx * 0.010, wz * 0.010, 6, 2.05, 0.55);
        double ridgedSharp = ridged * ridged * ridged;

        double talus = ridgedMultifractal(detailNoise, wx * 0.045, wz * 0.045, 4, 2.1, 0.5)
                * mountainness * ridged;

        double land = 3.0 + continentalRise + mountainness * 130.0 * ridgedSharp
                + macro * 4.0 + detail * 1.5 + talus * 10.0
                + plains * (PlainsLand.HILL_LIFT + macro * PlainsLand.HILL_AMP);

        double ridge = ridgeStrength(wx, wz, plains);
        double ridgeLandMask = smoothstep(0.04, 0.22, continentality);
        land += ridgeLandMask * ridge * (92.0 + 34.0 * ridgedSharp);

        double height = lerp(deepOcean, shelf, smoothstep(-0.42, -0.16, continentality));
        height = lerp(height, beach, smoothstep(-0.20, -0.02, continentality));
        height = lerp(height, land, smoothstep(-0.06, 0.10, continentality));

        AeroRiverNetwork.Sample net = rivers.sample(wx, wz, continentality);
        if (net.valley() < 1.0) {
            double relief = height - VALLEY_BASE_Y;
            if (relief > 0.0) {
                height = VALLEY_BASE_Y + relief * (VALLEY_MIN_ALLOW + (1.0 - VALLEY_MIN_ALLOW) * net.valley());
            }
        }

        double plateauMask = 0.0;
        double plateauRidge = Math.max(ridge, plains);
        if (PlateauTerrace.gate(continentality, plateauRidge) > 0.0) {
            double pn = plateauNoise.fbm2D(wx * PlateauTerrace.NOISE_FREQ, wz * PlateauTerrace.NOISE_FREQ, 3, 2.0, 0.5);
            plateauMask = PlateauTerrace.mask(pn, continentality, plateauRidge);
            height = PlateauTerrace.column(plateauNoise, height, wx, wz, plateauMask, bridges);
        }
        if (plateauOut != null) plateauOut[0] = PlateauTerrace.isPlateauBiome(plateauMask, continentality, plateauRidge, 0.0);

        double lowland = 1.0 - smoothstep(20.0, 50.0, height);
        double riverBed = SEA_LEVEL - (5.0 + riverNoise.noise2D(wx * 0.018, wz * 0.018) * 0.5);
        height = lerp(height, Math.min(height, riverBed), net.river() * lowland);
        double lakeDepth = 4.0 + 8.0 * net.lake()
                + (SEA_LEVEL - DEEP_LAKE_FLOOR_Y - 12.0) * Math.pow(net.deep(), 1.5);
        double lakeBed = SEA_LEVEL - lakeDepth;
        height = lerp(height, Math.min(height, lakeBed), net.lake() * lowland);

        int finalHeight = (int) Math.round(height);
        return Math.max(MIN_Y + BEDROCK_LAYERS + 1, Math.min(220, finalHeight));
    }

    public boolean isDeepLake(int wx, int wz) {
        AeroRiverNetwork.Sample net = rivers.sample(wx, wz, getContinentality(wx, wz));
        if (net.deep() <= DEEP_LAKE_BIOME_THRESHOLD) return false;
        return getHeight(wx, wz) <= SEA_LEVEL - DEEP_LAKE_MIN_DEPTH;
    }

    public boolean isRiverChannel(int wx, int wz) {
        AeroRiverNetwork.Sample net = rivers.sample(wx, wz, getContinentality(wx, wz));
        return net.river() >= AeroRiverNetwork.RIVER_BIOME_MIN
                && AeroRiverNetwork.isChannel(net.river(), net.lake(), getHeight(wx, wz), SEA_LEVEL);
    }

    public int[] getDeepLakeCentre(int chunkX, int chunkZ) {
        int[] c = rivers.deepLakeCentre(chunkX, chunkZ);
        if (c == null) return null;
        return getHeight(c[0], c[1]) <= DEEP_LAKE_FLOOR_Y + 1 ? c : null;
    }

    public int[] plateauBridgeVoid(int wx, int wz, int surfaceY) {
        double bridge = PlateauTerrace.bridgeAt(plateauNoise, wx, wz);
        if (bridge < PlateauTerrace.BRIDGE_VOID_MIN
                || Math.abs(PlateauTerrace.canyonNoise(plateauNoise, wx, wz)) >= PlateauTerrace.CANYON_W1) return null;
        int floorY = getHeightNoBridge(wx, wz);
        return PlateauTerrace.hasBridgeVoid(bridge, floorY, surfaceY)
                ? new int[] {floorY, surfaceY - PlateauTerrace.DECK} : null;
    }

    public double getPlateauMask(int wx, int wz) {
        return getPlateauMask(wx, wz, getContinentality(wx, wz), getRidgeStrength(wx, wz));
    }

    public static final BiomeSurfaceInfo PLATEAU_SURFACE = classifyPath("ashen_plateau");

    public double getPlateauMask(int wx, int wz, double continentality, double ridge) {
        ridge = Math.max(ridge, getPlainsMask(wx, wz));
        if (PlateauTerrace.gate(continentality, ridge) <= 0.0) return 0.0;
        double n = plateauNoise.fbm2D(wx * PlateauTerrace.NOISE_FREQ, wz * PlateauTerrace.NOISE_FREQ, 3, 2.0, 0.5);
        return PlateauTerrace.mask(n, continentality, ridge);
    }

    public double getRidgeStrength(int wx, int wz) {
        return ridgeStrength(wx, wz, getPlainsMask(wx, wz));
    }

    private double ridgeStrength(int wx, int wz, double plains) {
        double field = 1.0 - Math.abs(ridgeNoise.fbm2D(wx * 0.00125, wz * 0.00125, 4, 2.0, 0.5));
        return smoothstep(0.72, 0.90, field) * (1.0 - plains);
    }

    private static double ridgedMultifractal(AeroNoise noise, double x, double z, int octaves, double lacunarity, double gain) {
        double sum = 0.0, amplitude = 0.5, frequency = 1.0, max = 0.0;
        for (int i = 0; i < octaves; i++) {
            double n = 1.0 - Math.abs(noise.noise2D(x * frequency, z * frequency));
            n *= n;
            sum += n * amplitude;
            max += amplitude;
            frequency *= lacunarity;
            amplitude *= gain;
        }
        return sum / max;
    }

    private static double smoothstep(double edge0, double edge1, double value) {
        double t = Math.max(0.0, Math.min(1.0, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }

    private static double lerp(double from, double to, double progress) {
        return from + (to - from) * progress;
    }

    public int getTopmostHeight(int wx, int wz) {
        int solid = getHeight(wx, wz);
        return Math.max(solid, SEA_LEVEL);
    }

    public void fillTerrain(ChunkWriter writer, int chunkX, int chunkZ) {
        Layer1ColumnCache cache = getColumnCache(chunkX, chunkZ);
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;

        for (int lx = 0; lx < 16; lx++) {
            int wx = startX + lx;
            int xOffset = lx << 4;
            for (int lz = 0; lz < 16; lz++) {
                int wz = startZ + lz;
                int idx = xOffset | lz;

                int surfaceY = cache.surfaceY[idx];
                boolean hasCave = surfaceY >= SEA_LEVEL;
                int caveTop = cache.caveTop[idx];
                int caveBottom = cache.caveBottom[idx];
                int lushTop = cache.lushAirTop[idx];
                int lushFloor = cache.lushFloor[idx];
                AeroCenote.Column cenote = cache.cenote[idx];

                for (int y = MIN_Y; y < MIN_Y + BEDROCK_LAYERS; y++) {
                    if (y == MIN_Y) {
                        writer.setBlockState(wx, y, wz, BS_BEDROCK);
                    } else {
                        double r = detailNoise.noise2D(wx * 0.5, wz * 0.5 + y * 13.0);
                        writer.setBlockState(wx, y, wz, (r > 0.0) ? BS_BEDROCK : BS_DEEPSLATE);
                    }
                }

                for (int y = MIN_Y + BEDROCK_LAYERS; y <= surfaceY; y++) {
                    if (hasCave && y >= caveBottom && y <= caveTop) {
                        continue;
                    }
                    if (lushTop != LUSH_NONE && y > lushFloor && y <= lushTop) {
                        continue;
                    }

                    if (cenote != null) {
                        if (y >= cenote.airLo() && y <= cenote.airHi()) continue;
                        if (y >= cenote.clayLo() && y <= cenote.clayHi()) {
                            writer.setBlockState(wx, y, wz, BS_CLAY);
                            continue;
                        }
                    }

                    if (y < -8) {
                        writer.setBlockState(wx, y, wz, BS_DEEPSLATE);
                    } else if (y <= 0) {
                        double r = detailNoise.noise2D(wx * 0.1, wz * 0.1 + y * 0.2);
                        writer.setBlockState(wx, y, wz, (r > 0.0) ? BS_DEEPSLATE : BS_STONE);
                    } else {
                        writer.setBlockState(wx, y, wz, BS_STONE);
                    }
                }

                if (surfaceY < SEA_LEVEL) {
                    for (int y = surfaceY + 1; y <= SEA_LEVEL; y++) {
                        writer.setBlockState(wx, y, wz, BS_WATER);
                    }
                }
            }
        }

        decorateCaveCeiling(writer, chunkX, chunkZ, cache);
        decorateCaveFloor(writer, chunkX, chunkZ, cache);
        decorateLushCavity(writer, chunkX, chunkZ, cache);
        decorateCenote(writer, chunkX, chunkZ, cache);
    }

    private void decorateCenote(ChunkWriter writer, int chunkX, int chunkZ, Layer1ColumnCache cache) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        int cenoteColumns = 0, dripColumns = 0;

        for (int lx = 0; lx < 16; lx++) {
            int wx = startX + lx;
            for (int lz = 0; lz < 16; lz++) {
                int wz = startZ + lz;
                int idx = (lx << 4) | lz;
                AeroCenote.Column cn = cache.cenote[idx];
                if (cn == null || cn.airLo() > cn.airHi()) continue;
                cenoteColumns++;
                int waterY = cn.waterY();
                int floorY = cn.airLo();

                for (int y = floorY; y <= waterY; y++) {
                    writer.setBlockState(wx, y, wz, BS_WATER);
                }

                if (floorY < waterY) {
                    double fr = ((lushHash(wx, wz, 0x5EA64A55L) >>> 11) & 0xFFFF) / 65536.0;
                    if (fr < CENOTE_PICKLE_CHANCE) {
                        writer.setBlockState(wx, floorY, wz, BS_SEA_PICKLE.setValue(SeaPickleBlock.PICKLES,
                                1 + (int) (((lushHash(wx, wz, 0x71C41E5L) >>> 29) & 0xFFFF) % 4)));
                    } else if (fr < CENOTE_PICKLE_CHANCE + CENOTE_SEAGRASS_CHANCE) {
                        writer.setBlockState(wx, floorY, wz, BS_SEAGRASS);
                    }
                }

                int ceilY = cn.airHi();
                if (ceilY == AeroCenote.OPEN || ceilY <= waterY + 1 || ceilY >= cache.surfaceY[idx]) continue;
                long dh = lushHash(wx, wz, 0x0D21B570L);
                if (((dh >>> 11) & 0xFFFF) / 65536.0 >= CENOTE_DRIPSTONE_CHANCE) continue;
                dripColumns++;
                boolean twoLong = ceilY - 1 > waterY + 1 && ((dh >>> 29) & 1) == 0;
                writer.setBlockState(wx, ceilY, wz, dripstone(twoLong
                        ? net.minecraft.world.level.block.state.properties.DripstoneThickness.FRUSTUM
                        : net.minecraft.world.level.block.state.properties.DripstoneThickness.TIP));
                if (twoLong) {
                    writer.setBlockState(wx, ceilY - 1, wz,
                            dripstone(net.minecraft.world.level.block.state.properties.DripstoneThickness.TIP));
                }
            }
        }
        if (cenoteColumns > 0) {
            AeroCenote c = cenoteAt(startX, startZ);
            LOGGER.info("[Cenote] chunk ({},{}) decorated: {} sphere columns, {} dripstone columns (cell centre ({},{}) r={} waterY={})",
                    chunkX, chunkZ, cenoteColumns, dripColumns, c.cx(), c.cz(), c.radius(), c.waterY());
        }
    }

    private static BlockState dripstone(net.minecraft.world.level.block.state.properties.DripstoneThickness t) {
        return Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
                .setValue(PointedDripstoneBlock.THICKNESS, t);
    }

    private void decorateLushCavity(ChunkWriter writer, int chunkX, int chunkZ, Layer1ColumnCache cache) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;

        for (int lx = 0; lx < 16; lx++) {
            int wx = startX + lx;
            int xOffset = lx << 4;
            for (int lz = 0; lz < 16; lz++) {
                int wz = startZ + lz;
                int idx = xOffset | lz;

                int airTop = cache.lushAirTop[idx];
                if (airTop == LUSH_NONE) continue;
                int floorY = cache.lushFloor[idx];

                writer.setBlockState(wx, airTop + 1, wz, BS_MOSS_BLOCK);

                boolean wet = lushIsWet(floorY);
                if (wet) {
                    writer.setBlockState(wx, floorY, wz, BS_CLAY);
                    writer.setBlockState(wx, floorY - 1, wz, BS_CLAY);
                    for (int y = floorY + 1; y <= LUSH_WATER_Y; y++) {
                        writer.setBlockState(wx, y, wz, BS_WATER);
                    }
                } else {
                    writer.setBlockState(wx, floorY, wz, BS_MOSS_BLOCK);
                }

                int vineLen = lushVineLength(wx, wz, airTop, floorY);
                if (vineLen > 0) {
                    long vh = lushHash(wx, wz, 0x7F4A7C15L);
                    for (int i = 0; i < vineLen - 1; i++) {
                        boolean berry = ((vh >>> i) & 3L) == 0L;
                        writer.setBlockState(wx, airTop - i, wz, berry ? BS_VINE_PLANT_BERRIES : BS_VINE_PLANT_BARE);
                    }
                    writer.setBlockState(wx, airTop - (vineLen - 1), wz, BS_VINE_HEAD_BERRIES);
                }

                double roll = (lushHash(wx, wz, 0x2545F491L) >>> 16 & 0xFFFF) / 65536.0;
                if (wet) {
                    if (roll < 0.05) writer.setBlockState(wx, LUSH_WATER_Y + 1, wz, BS_LILY_PAD);
                } else if (airTop - floorY >= 3) {
                    int py = floorY + 1;
                    if (roll < 0.18) {
                        writer.setBlockState(wx, py, wz, BS_SHORT_GRASS);
                    } else if (roll < 0.26) {
                        writer.setBlockState(wx, py, wz, BS_TALL_GRASS_LOWER);
                        writer.setBlockState(wx, py + 1, wz, BS_TALL_GRASS_UPPER);
                    } else if (roll < 0.36) {
                        writer.setBlockState(wx, py, wz, BS_MOSS_CARPET);
                    } else if (roll < 0.385) {
                        writer.setBlockState(wx, py, wz, BS_AZALEA);
                    } else if (roll < 0.40) {
                        writer.setBlockState(wx, py, wz, BS_FLOWERING_AZALEA);
                    } else if (roll < 0.75) {
                        writer.setBlockState(wx, py, wz, BS_GLOW_LICHEN_FLOOR);
                    }
                }
            }
        }
    }

    private void decorateCaveCeiling(ChunkWriter writer, int chunkX, int chunkZ, Layer1ColumnCache cache) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;

        BlockState mossBlock   = Blocks.MOSS_BLOCK.defaultBlockState();
        BlockState glowLichen  = Blocks.GLOW_LICHEN.defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
        BlockState vineBerries = Blocks.CAVE_VINES.defaultBlockState()
                .setValue(BlockStateProperties.BERRIES, true);
        BlockState vineNoBerry = Blocks.CAVE_VINES.defaultBlockState()
                .setValue(BlockStateProperties.BERRIES, false);

        for (int lx = 0; lx < 16; lx++) {
            int wx = startX + lx;
            int xOffset = lx << 4;
            for (int lz = 0; lz < 16; lz++) {
                int wz = startZ + lz;
                int idx = xOffset | lz;

                int surfaceY = cache.surfaceY[idx];
                if (surfaceY < SEA_LEVEL) continue;

                int top = cache.caveTop[idx];
                int bottom = cache.caveBottom[idx];
                if (top < bottom) continue;

                int ceilingBlockY = top + 1;
                if (ceilingBlockY > surfaceY) continue;

                double mossNoise = caveLushNoise.fbm2D(wx * 0.05, wz * 0.05, 2, 2.0, 0.5);
                if (mossNoise <= 0.05) continue;

                writer.setBlockState(wx, ceilingBlockY, wz, mossBlock);

                double lichenRoll = caveLushNoise.noise2D(wx * 0.11 + 100.0, wz * 0.11);
                if (lichenRoll > -0.2) {
                    writer.setBlockState(wx, top, wz, glowLichen);
                }

                double vineRoll = caveLushNoise.noise2D(wx * 0.17 + 500.0, wz * 0.17 + 500.0);
                if (vineRoll > 0.55) {
                    int vineLen = 1 + ((int) (Math.abs(vineRoll) * 100.0) % 4);
                    for (int i = 0; i < vineLen; i++) {
                        int vy = top - 1 - i;
                        if (vy < bottom) break;
                        boolean isLast = i == vineLen - 1;
                        writer.setBlockState(wx, vy, wz, isLast ? vineBerries : vineNoBerry);
                    }
                }
            }
        }
    }

    private void decorateCaveFloor(ChunkWriter writer, int chunkX, int chunkZ, Layer1ColumnCache cache) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;

        BlockState glowLichenUp = Blocks.GLOW_LICHEN.defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);

        for (int lx = 0; lx < 16; lx++) {
            int wx = startX + lx;
            int xOffset = lx << 4;
            for (int lz = 0; lz < 16; lz++) {
                int wz = startZ + lz;
                int idx = xOffset | lz;

                int surfaceY = cache.surfaceY[idx];
                if (surfaceY < SEA_LEVEL) continue;

                int bottom = cache.caveBottom[idx];
                int top = cache.caveTop[idx];
                if (bottom > top) continue;
                if (bottom - 1 < MIN_Y + BEDROCK_LAYERS) continue;

                double lichenRoll = caveLushNoise.noise2D(wx * 0.11 + 900.0, wz * 0.11 + 900.0);
                if (lichenRoll > -0.2) {
                    writer.setBlockState(wx, bottom, wz, glowLichenUp);
                }
            }
        }
    }

    public record SurfaceBlocks(BlockState top, BlockState under) {}

    public static SurfaceBlocks surfaceBlocks(BiomeSurfaceInfo info, int surfaceY) {
        BlockState topBlock = BS_GRASS;
        BlockState underBlock = BS_DIRT;

        if (surfaceY < SEA_LEVEL) {
            if (surfaceY <= SEA_LEVEL - 8) {
                topBlock = BS_GRAVEL;
                underBlock = BS_GRAVEL;
            } else {
                topBlock = BS_SAND;
                underBlock = BS_SANDSTONE;
            }
        } else if (info.type() != SurfaceType.DEFAULT) {
            if (info.type() == SurfaceType.COLD) {
                if (surfaceY >= 60) {
                    topBlock = BS_SNOW_BLOCK;
                    underBlock = BS_STONE;
                }
            } else if (info.type() == SurfaceType.BADLANDS) {
                topBlock = BS_RED_SAND;
                underBlock = getBadlandsBand(surfaceY - 1);
            } else if (info.type() == SurfaceType.STONY || info.type() == SurfaceType.KARST) {
                topBlock = info.type().top;
                underBlock = getStoneskyBand(surfaceY - 1);
            } else if (info.type() == SurfaceType.STRATA) {
                topBlock = info.type().top;
                underBlock = getStrataBand(surfaceY - 1);
            } else {
                topBlock = info.type().top;
                underBlock = info.type().under;
            }
        } else if (surfaceY >= 60) {
            topBlock = BS_SNOW_BLOCK;
            underBlock = BS_STONE;
        }
        return new SurfaceBlocks(topBlock, underBlock);
    }

    public enum SurfaceType {
        DEFAULT(BS_GRASS, BS_DIRT),
        DESERT(BS_SAND, BS_SANDSTONE),
        BADLANDS(BS_RED_SAND, BS_TERRACOTTA),
        BEACH(BS_SAND, BS_SANDSTONE),
        STONY(BS_STONE, BS_STONE),
        COLD(null, null),
        VOLCANIC(BS_BASALT, BS_BLACKSTONE),
        KARST(BS_CALCITE, BS_STONE),
        PODZOL(BS_PODZOL, BS_DIRT),
        FARMLAND(BS_FARMLAND, BS_DIRT),
        STRATA(BS_ANDESITE, BS_STONE);

        final BlockState top;
        final BlockState under;

        SurfaceType(BlockState top, BlockState under) {
            this.top = top;
            this.under = under;
        }
    }

    public record BiomeSurfaceInfo(SurfaceType type, boolean isCold, boolean isWarmOcean, boolean isFrozenOcean) {}

    private final ConcurrentHashMap<Holder<Biome>, BiomeSurfaceInfo> surfaceInfoCache =
            new ConcurrentHashMap<>(64);

    private BiomeSurfaceInfo getSurfaceInfo(Holder<Biome> holder) {
        return surfaceInfoCache.computeIfAbsent(holder, this::classifyBiome);
    }

    private BiomeSurfaceInfo classifyBiome(Holder<Biome> holder) {
        String path = holder.unwrapKey().map(k -> k.location().getPath()).orElse("plains");
        return classifyPath(path);
    }

    private static final ConcurrentHashMap<String, BiomeSurfaceInfo> PATH_INFO_CACHE =
            new ConcurrentHashMap<>(64);

    public static BiomeSurfaceInfo surfaceInfoForBiomeName(String biomeName) {
        if (biomeName == null) {
            return PATH_INFO_CACHE.computeIfAbsent("plains", Layer1TerrainGenerator::classifyPath);
        }
        int colon = biomeName.indexOf(':');
        String path = colon >= 0 ? biomeName.substring(colon + 1) : biomeName;
        return PATH_INFO_CACHE.computeIfAbsent(path, Layer1TerrainGenerator::classifyPath);
    }

    private static BiomeSurfaceInfo classifyPath(String path) {
        boolean warm = path.contains("warm");
        boolean frozen = path.contains("frozen");
        boolean isCold = path.contains("snowy") || frozen;

        SurfaceType type;
        if (path.contains("desert")) {
            type = SurfaceType.DESERT;
        } else if (path.contains("badlands")) {
            type = SurfaceType.BADLANDS;
        } else if (path.contains("beach") || path.contains("ocean")) {
            type = SurfaceType.BEACH;
        } else if (path.contains("wheat")) {
            type = SurfaceType.FARMLAND;
        } else if (path.contains("stony")) {
            type = SurfaceType.STONY;
        } else if (isCold) {
            type = SurfaceType.COLD;
        } else if (path.contains("ashen_plateau")) {
            type = SurfaceType.STRATA;
        } else if (path.contains("volcanic")) {
            type = SurfaceType.VOLCANIC;
        } else if (path.contains("karst")) {
            type = SurfaceType.KARST;
        } else if (path.contains("heather") || path.contains("old_growth") || path.contains("taiga")) {
            type = SurfaceType.PODZOL;
        } else {
            type = SurfaceType.DEFAULT;
        }

        return new BiomeSurfaceInfo(type, isCold, warm, frozen);
    }

    public int sampleKelpHeight(int wx, int wz, int surfaceY, boolean isFrozenOcean) {
        int waterDepth = SEA_LEVEL - surfaceY;
        if (waterDepth < 2) return 0;

        double veg = oceanVegNoise.fbm2D(wx * 0.03, wz * 0.03, 3, 2.0, 0.5);
        if (veg > 0.35 && waterDepth >= 6 && !isFrozenOcean) {
            int kelpHeight = 3 + (int) (detailNoise.noise2D(wx * 0.1, wz * 0.1) * 8.0);
            return Math.max(2, Math.min(kelpHeight, waterDepth - 2));
        }
        if (veg > 0.10 && surfaceY + 1 < SEA_LEVEL) {
            return 1;
        }
        return 0;
    }

    public void buildSurface(ChunkAccess chunk, BiFunction<Integer, Integer, Holder<Biome>> biomeGetter) {
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        Layer1ColumnCache cache = getColumnCache(chunkX, chunkZ);

        int startX = chunk.getPos().getMinBlockX();
        int startZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int lx = 0; lx < 16; lx++) {
            int wx = startX + lx;
            int xOffset = lx << 4;
            for (int lz = 0; lz < 16; lz++) {
                int wz = startZ + lz;
                int idx = xOffset | lz;

                AeroCenote.Column cn = cache.cenote[idx];
                if (cn != null && cn.airHi() >= cache.surfaceY[idx]) continue;

                int surfaceY = cache.surfaceY[idx];
                Holder<Biome> biomeHolder = biomeGetter.apply(wx, wz);
                boolean plateau = cache.plateau[idx];
                BiomeSurfaceInfo info = plateau ? PLATEAU_SURFACE : getSurfaceInfo(biomeHolder);

                boolean underWater = surfaceY < SEA_LEVEL;

                SurfaceBlocks surfaceBlocks = surfaceBlocks(info, surfaceY);
                BlockState topBlock = surfaceBlocks.top();

                boolean hasBands = info.type() == SurfaceType.BADLANDS;
                boolean hasStoneskyBands = info.type() == SurfaceType.STONY || info.type() == SurfaceType.KARST;
                boolean hasStrataBands = info.type() == SurfaceType.STRATA;
                int depth = hasBands ? BADLANDS_DEPTH : ((hasStoneskyBands || hasStrataBands) ? 8 : 3);
                if (cache.lushAirTop[idx] != LUSH_NONE) depth = Math.min(depth, LUSH_CRUST - 1);

                pos.set(wx, surfaceY, wz);
                chunk.setBlockState(pos, topBlock, false);
                if (info.type() == SurfaceType.FARMLAND && !underWater && !plateau) {
                    pos.set(wx, surfaceY + 1, wz);
                    chunk.setBlockState(pos, BS_WHEAT, false);
                    pos.set(wx, surfaceY, wz);
                }

                for (int d = 1; d <= depth; d++) {
                    int y = surfaceY - d;
                    if (cn != null && y >= cn.clayLo() && y <= cn.clayHi()) continue;
                    if (y > MIN_Y + BEDROCK_LAYERS) {
                        pos.set(wx, y, wz);
                        BlockState bandBlock = hasBands ? getBadlandsBand(y)
                                : hasStoneskyBands ? getStoneskyBand(y)
                                : hasStrataBands ? getStrataBand(y)
                                : surfaceBlocks.under();
                        chunk.setBlockState(pos, bandBlock, false);
                    }
                }

                if (cn != null) {
                    AeroCenote c = cenoteAt(wx, wz);
                    if (wx == c.spotX() && wz == c.spotZ()) {
                        pos.set(wx, surfaceY, wz);
                        chunk.setBlockState(pos, BS_WATER, false);
                        chunk.markPosForPostprocessing(pos);
                    }
                }

                if (plateau) {
                    int[] bridgeVoid = plateauBridgeVoid(wx, wz, surfaceY);
                    if (bridgeVoid != null) {
                        for (int y = bridgeVoid[0] + 1; y <= bridgeVoid[1]; y++) {
                            pos.set(wx, y, wz);
                            chunk.setBlockState(pos, Blocks.AIR.defaultBlockState(), false);
                        }
                        pos.set(wx, bridgeVoid[0], wz);
                        chunk.setBlockState(pos, surfaceBlocks(info, bridgeVoid[0]).top(), false);
                    }
                }

                if (underWater && info.isFrozenOcean()) {
                    pos.set(wx, SEA_LEVEL, wz);
                    chunk.setBlockState(pos, BS_ICE, false);
                }

                if (underWater && surfaceY < SEA_LEVEL - 1) {
                    placeUnderwaterFeatures(chunk, wx, surfaceY, wz, info.isWarmOcean, info.isFrozenOcean);
                }
            }
        }
    }

    private void placeUnderwaterFeatures(ChunkAccess chunk, int wx, int surfaceY, int wz, boolean isWarmOcean, boolean isFrozenOcean) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int waterDepth = SEA_LEVEL - surfaceY;

        if (isWarmOcean && waterDepth >= 4) {
            double cNoise = coralNoise.fbm2D(wx * 0.05, wz * 0.05, 3, 2.0, 0.5);
            if (cNoise > 0.40) {
                int coralTypeIdx = Math.abs((int) (coralNoise.noise2D(wx * 0.2, wz * 0.2) * 10)) % BS_CORAL_BLOCKS.length;
                int reefHeight = 1 + (int) ((cNoise - 0.40) * 10.0);
                reefHeight = Math.min(reefHeight, waterDepth - 2);

                for (int h = 1; h <= reefHeight; h++) {
                    pos.set(wx, surfaceY + h, wz);
                    chunk.setBlockState(pos, BS_CORAL_BLOCKS[coralTypeIdx], false);
                }

                int topY = surfaceY + reefHeight + 1;
                if (topY < SEA_LEVEL) {
                    pos.set(wx, topY, wz);
                    BlockState decor = (cNoise > 0.55) ? BS_CORALS[coralTypeIdx] : BS_CORAL_FANS[coralTypeIdx];
                    chunk.setBlockState(pos, decor, false);
                }
                return;
            }
        }

        double veg = oceanVegNoise.fbm2D(wx * 0.03, wz * 0.03, 3, 2.0, 0.5);
        if (veg > 0.35 && waterDepth >= 6 && !isFrozenOcean) {
            int kelpHeight = 3 + (int) (detailNoise.noise2D(wx * 0.1, wz * 0.1) * 8.0);
            kelpHeight = Math.max(2, Math.min(kelpHeight, waterDepth - 2));

            for (int k = 1; k < kelpHeight; k++) {
                pos.set(wx, surfaceY + k, wz);
                chunk.setBlockState(pos, BS_KELP_PLANT, false);
            }
            pos.set(wx, surfaceY + kelpHeight, wz);
            chunk.setBlockState(pos, BS_KELP, false);
            return;
        }

        if (veg > 0.10 && surfaceY + 1 < SEA_LEVEL) {
            pos.set(wx, surfaceY + 1, wz);
            chunk.setBlockState(pos, BS_SEAGRASS, false);
        }
    }
}