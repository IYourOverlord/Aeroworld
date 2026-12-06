package org.example.aeroworld.worldgen.cache;

public final class IslandData {

    public final int cx;
    public final int cz;

    public final int bottomY;
    public final int topY;

    public final double radius;

    public final int    shapeProfile;
    public final double shapeNoiseIntensity;

    public final double[] ellipsoidAxes;

    public final double[][] tentacleData;

    public final BodyType bodyType;

    public final double wallThickness;

    public final double[] innerAxes;

    public final double[] ringRadii;

    public IslandData(int cx, int cz, int bottomY, int topY, double radius,
                      int shapeProfile, double shapeNoiseIntensity) {
        this.cx                   = cx;
        this.cz                   = cz;
        this.bottomY              = bottomY;
        this.topY                 = topY;
        this.radius               = radius;
        this.shapeProfile         = shapeProfile;
        this.shapeNoiseIntensity  = shapeNoiseIntensity;
        this.ellipsoidAxes        = null;
        this.tentacleData         = null;
        this.bodyType             = null;
        this.wallThickness        = 0.0;
        this.innerAxes            = null;
        this.ringRadii            = null;
    }

    public IslandData(int cx, int cz, int bottomY, int topY, double radius) {
        this(cx, cz, bottomY, topY, radius, -1, 0.0);
    }

    public IslandData(int cx, int cz, int bottomY, int topY, double radius,
                      double[] ellipsoidAxes) {
        this(cx, cz, bottomY, topY, radius, ellipsoidAxes, null, 0.0, null, null);
    }

    public IslandData(int cx, int cz, int bottomY, int topY, double radius,
                      double[] ellipsoidAxes, BodyType bodyType, double wallThickness,
                      double[] innerAxes, double[] ringRadii) {
        this.cx                   = cx;
        this.cz                   = cz;
        this.bottomY              = bottomY;
        this.topY                 = topY;
        this.radius               = radius;
        this.shapeProfile         = -1;
        this.shapeNoiseIntensity  = 0.0;
        this.ellipsoidAxes        = ellipsoidAxes;
        this.tentacleData         = null;
        this.bodyType             = bodyType;
        this.wallThickness        = wallThickness;
        this.innerAxes            = innerAxes;
        this.ringRadii            = ringRadii;
    }

    public IslandData(int cx, int cz, int bottomY, int topY, double radius,
                      double[][] tentacleData) {
        this.cx                   = cx;
        this.cz                   = cz;
        this.bottomY              = bottomY;
        this.topY                 = topY;
        this.radius               = radius;
        this.shapeProfile         = -1;
        this.shapeNoiseIntensity  = 0.0;
        this.ellipsoidAxes        = null;
        this.tentacleData         = tentacleData;
        this.bodyType             = null;
        this.wallThickness        = 0.0;
        this.innerAxes            = null;
        this.ringRadii            = null;
    }

    public int height() {
        return topY - bottomY;
    }

    public int centerY() {
        return (bottomY + topY) / 2;
    }

    public double getEffectiveRadius() {
        if (ringRadii != null) return ringRadii[5];
        return (ellipsoidAxes != null) ? Math.max(ellipsoidAxes[0], ellipsoidAxes[2]) : radius;
    }
}
