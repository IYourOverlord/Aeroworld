package org.example.aeroworld.worldgen.layer;

import org.example.aeroworld.worldgen.noise.AeroNoise;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleBinaryOperator;

public final class AeroRiverNetwork {

    static final int CELL = 640;
    static final double WET = -0.12;
    private static final int CACHE_LIMIT = 16384;
    private static final int[][] NEIGHBOURS = {{-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}};

    record Node(double x, double z, double cont, long h) {}

    record Cell(Node node, boolean hasTarget, int ti, int tj, int imp, double lakeR, boolean shown, boolean deep) {}

    public record Sample(double river, double lake, double deep, double valley) {
        public Sample(double river, double lake, double deep) {
            this(river, lake, deep, 1.0);
        }
    }

    static final double VALLEY_RAMP = 80.0;
    static final double VALLEY_OUTER_MAX = 96.0;
    static final double MEANDER_AMP = 32.0;
    static final double MEANDER_LENGTH = 220.0;

    public static final double RIVER_BIOME_MIN = 0.5;

    public static boolean isChannel(double river, double lake, int height, int seaLevel) {
        return river >= RIVER_BIOME_MIN && lake < river && height < seaLevel;
    }

    static final double DEEP_LAKE_SHARE = 0.10;

    private final long seed;
    private final DoubleBinaryOperator continentality;
    private final AeroNoise noise;
    private final double warp;
    private final ConcurrentHashMap<Long, Node> nodes = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Cell> cells = new ConcurrentHashMap<>();

    public AeroRiverNetwork(long seed, DoubleBinaryOperator continentality) {
        this(seed, continentality, 1.0);
    }

    AeroRiverNetwork(long seed, DoubleBinaryOperator continentality, double warp) {
        this.seed = seed;
        this.continentality = continentality;
        this.noise = new AeroNoise(seed ^ 0xC3815F29L);
        this.warp = warp;
    }


    private static long key(int i, int j) {
        return ((long) i << 32) | (j & 0xFFFFFFFFL);
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static double unit(long h, int shift) {
        return ((h >>> shift) & 0xFFFFF) / 1048576.0;
    }

    Node node(int i, int j) {
        long k = key(i, j);
        Node n = nodes.get(k);
        if (n == null) {
            if (nodes.size() > CACHE_LIMIT) nodes.clear();
            long h = mix(seed ^ mix(k));
            double x = (i + 0.2 + 0.6 * unit(h, 0)) * CELL, z = (j + 0.2 + 0.6 * unit(h, 20)) * CELL;
            n = new Node(x, z, continentality.applyAsDouble(x, z), h);
            nodes.put(k, n);
        }
        return n;
    }

    private int[] target(int i, int j) {
        Node n = node(i, j);
        if (n.cont() < WET) return null;
        int[] best = null;
        double bestCont = n.cont();
        for (int[] d : NEIGHBOURS) {
            double c = node(i + d[0], j + d[1]).cont();
            if (c < bestCont) {
                bestCont = c;
                best = new int[]{i + d[0], j + d[1]};
            }
        }
        return best;
    }

    private int importance(int i, int j) {
        int imp = 1;
        for (int[] d : NEIGHBOURS) {
            int[] t = target(i + d[0], j + d[1]);
            if (t != null && t[0] == i && t[1] == j) imp++;
        }
        return imp;
    }

    private boolean shown(int i, int j) {
        return target(i, j) != null && (importance(i, j) >= 2 || unit(mix(node(i, j).h() ^ 0x5DEECE66DL), 40) < 0.35);
    }

    private boolean source(int i, int j) {
        if (!shown(i, j)) return false;
        for (int[] d : NEIGHBOURS) {
            int[] t = target(i + d[0], j + d[1]);
            if (t != null && t[0] == i && t[1] == j && shown(i + d[0], j + d[1])) return false;
        }
        return true;
    }

    Cell cell(int i, int j) {
        long k = key(i, j);
        Cell c = cells.get(k);
        if (c == null) {
            if (cells.size() > CACHE_LIMIT) cells.clear();
            Node n = node(i, j);
            int[] t = target(i, j);
            int imp = importance(i, j);
            long h2 = mix(n.h() ^ 0x5DEECE66DL);
            boolean sink = t == null && n.cont() >= WET;
            double lakeR = sink ? 130 + 140 * unit(h2, 20) : t != null && unit(h2, 0) < 0.10 ? 100 + 90 * unit(h2, 20) : 0;
            boolean shown = shown(i, j);
            if (lakeR == 0 && source(i, j)) lakeR = 45 + 30 * unit(h2, 20);
            boolean deep = sink && unit(h2, 44) < DEEP_LAKE_SHARE;
            c = new Cell(n, t != null, t == null ? 0 : t[0], t == null ? 0 : t[1], imp, lakeR, shown, deep);
            cells.put(k, c);
        }
        return c;
    }


    private static double smoothstep(double e0, double e1, double v) {
        double t = Math.max(0.0, Math.min(1.0, (v - e0) / (e1 - e0)));
        return t * t * (3.0 - 2.0 * t);
    }

    private static double baseHalfWidth(int imp) {
        return 3.0 + 1.6 * Math.min(imp - 1, 4);
    }

    private double warpOffsetX(double wx, double wz) {
        return warp * (noise.fbm2D(wx * 0.0018 + 91.0, wz * 0.0018 - 37.0, 3, 2.0, 0.5) * 110.0
                + noise.noise2D(wx * 0.006 + 13.0, wz * 0.006 + 7.0) * 24.0);
    }

    private double warpOffsetZ(double wx, double wz) {
        return warp * (noise.fbm2D(wx * 0.0018 - 53.0, wz * 0.0018 + 71.0, 3, 2.0, 0.5) * 110.0
                + noise.noise2D(wx * 0.006 - 29.0, wz * 0.006 + 41.0) * 24.0);
    }

    double[] warped(double wx, double wz) {
        return new double[]{wx + warpOffsetX(wx, wz), wz + warpOffsetZ(wx, wz)};
    }

    public Sample sample(int wx, int wz, double cont) {
        double px = wx + warpOffsetX(wx, wz);
        double pz = wz + warpOffsetZ(wx, wz);
        int ci = (int) Math.floor(px / CELL), cj = (int) Math.floor(pz / CELL);
        double estuary = 1.0 + 2.2 * smoothstep(0.30, -0.02, cont);
        double shore = 1.0 + 0.18 * noise.noise2D(wx * 0.01 + 101.0, wz * 0.01 - 77.0);

        double river = 0, lake = 0, deep = 0, valley = 1.0;
        for (int di = -2; di <= 2; di++) {
            for (int dj = -2; dj <= 2; dj++) {
                Cell a = cell(ci + di, cj + dj);
                if (a.lakeR() > 0) {
                    double r = a.lakeR() * shore;
                    double d = Math.hypot(px - a.node().x(), pz - a.node().z());
                    double l = 1.0 - smoothstep(0.55 * r, r, d);
                    lake = Math.max(lake, l);
                    if (a.deep()) deep = Math.max(deep, l);
                    valley = Math.min(valley, smoothstep(0.55 * r, r + 40.0, d));
                }
                if (a.shown() && Math.abs(di) <= 1 && Math.abs(dj) <= 1) {
                    Cell b = cell(a.ti(), a.tj());
                    double abx = b.node().x() - a.node().x(), abz = b.node().z() - a.node().z();
                    double len = Math.hypot(abx, abz);
                    double along = ((px - a.node().x()) * abx + (pz - a.node().z()) * abz) / len;
                    double cross = ((pz - a.node().z()) * abx - (px - a.node().x()) * abz) / len;
                    double s = Math.max(0.0, Math.min(1.0, along / len));
                    double k = 2.0 * Math.PI / MEANDER_LENGTH;
                    double phase = k * s * len + 2.0 * Math.PI * unit(a.node().h(), 40)
                            + 2.0 * noise.noise2D(s * len * 0.006, unit(a.node().h(), 8) * 512.0);
                    double amp = warp * MEANDER_AMP, envelope = Math.sin(Math.PI * s);
                    double slope = amp * (k * Math.cos(phase) * envelope + Math.PI / len * Math.cos(Math.PI * s) * Math.sin(phase));
                    double d = Math.hypot(along - s * len, (cross - amp * envelope * Math.sin(phase)) / Math.sqrt(1.0 + slope * slope));
                    double hw = (baseHalfWidth(a.imp()) * (1 - s) + baseHalfWidth(b.imp()) * s) * estuary;
                    river = Math.max(river, 1.0 - smoothstep(0.45 * hw, hw, d));
                    valley = Math.min(valley, smoothstep(hw, Math.min(VALLEY_OUTER_MAX, hw + VALLEY_RAMP), d));
                }
            }
        }
        return new Sample(river, lake, deep, valley);
    }

    public int[] deepLakeCentre(int chunkX, int chunkZ) {
        double mx = chunkX * 16 + 8.0, mz = chunkZ * 16 + 8.0;
        int ci = (int) Math.floor(mx / CELL), cj = (int) Math.floor(mz / CELL);
        for (int di = -1; di <= 1; di++) {
            for (int dj = -1; dj <= 1; dj++) {
                Cell c = cell(ci + di, cj + dj);
                if (!c.deep()) continue;
                if (Math.abs(c.node().x() - mx) > 250 || Math.abs(c.node().z() - mz) > 250) continue;
                double wx = c.node().x(), wz = c.node().z();
                for (int it = 0; it < 8; it++) {
                    double nx = c.node().x() - warpOffsetX(wx, wz);
                    double nz = c.node().z() - warpOffsetZ(wx, wz);
                    wx = nx;
                    wz = nz;
                }
                int bx = (int) Math.round(wx), bz = (int) Math.round(wz);
                if ((bx >> 4) == chunkX && (bz >> 4) == chunkZ) return new int[]{bx, bz};
            }
        }
        return null;
    }
}
