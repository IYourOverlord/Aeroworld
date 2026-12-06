package org.example.aeroworld.worldgen.layer;

public record AeroCenote(int cx, int cz, int radius, int waterY, int spotX, int spotZ) {

    public static final int NO_SPOT = Integer.MIN_VALUE;

    public AeroCenote(int cx, int cz, int radius, int waterY) {
        this(cx, cz, radius, waterY, NO_SPOT, NO_SPOT);
    }

    public AeroCenote withSpot(int x, int z) {
        return new AeroCenote(cx, cz, radius, waterY, x, z);
    }

    public static final AeroCenote ABSENT = new AeroCenote(0, 0, 0, 0);

    public static final int OPEN = Short.MAX_VALUE;

    private static final double SHELL = 1.5;

    public record Column(int clayLo, int airLo, int airHi, int clayHi, int waterY) {}

    public int cutHeight() {
        return radius * 9 / 10;
    }

    public int openingRadius2() {
        int h = cutHeight();
        return radius * radius - h * h;
    }

    private static int reach(int m) {
        return m > 0 ? (int) Math.sqrt(m - 1) : -1;
    }

    public Column column(int wx, int wz) {
        if (radius == 0) return null;
        int dx = wx - cx, dz = wz - cz;
        int d2 = dx * dx + dz * dz;
        int kout = reach(radius * radius + 3 * radius + 2 - d2);
        if (kout < 0) return null;
        int kin = reach(radius * radius - d2);
        int cy = waterY;
        if (kin < 0) return new Column(cy - kout, cy + kout + 1, cy + kout, cy + kout, cy);
        if (d2 < openingRadius2()) return new Column(cy - kout, cy - kin, OPEN, OPEN, cy);
        return new Column(cy - kout, cy - kin, cy + kin, cy + kout, cy);
    }
}
