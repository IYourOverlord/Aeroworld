package org.example.aeroworld.worldgen.dh;

import org.example.aeroworld.worldgen.noise.AeroNoise;

import java.util.function.BiFunction;

public final class AeroCoarseSampleSelfCheck {

    static final int FLICKER = 2;
    static final int PATCH = 2048;
    static final long SEED = 12345L;

    static final AeroNoise HEIGHT = new AeroNoise(SEED ^ 0x9C0D1E2FL);
    static final AeroNoise DETAIL = new AeroNoise(SEED ^ 0x33445566L);

    static double ridged(AeroNoise noise, double x, double z, int octaves, double lac, double gain) {
        double sum = 0, amp = 0.5, freq = 1, max = 0;
        for (int i = 0; i < octaves; i++) {
            double n = 1.0 - Math.abs(noise.noise2D(x * freq, z * freq));
            sum += n * n * amp;
            max += amp;
            freq *= lac;
            amp *= gain;
        }
        return sum / max;
    }

    static double terrain(double wx, double wz) {
        double macro = HEIGHT.fbm2D(wx * 0.003, wz * 0.003, 5, 2.0, 0.5);
        double detail = DETAIL.noise2D(wx * 0.02, wz * 0.02);
        double r = ridged(HEIGHT, wx * 0.010, wz * 0.010, 6, 2.05, 0.55);
        double talus = ridged(DETAIL, wx * 0.045, wz * 0.045, 4, 2.1, 0.5) * r;
        return 3.0 + 11.0 + 130.0 * r * r * r + macro * 4.0 + detail * 1.5 + talus * 10.0;
    }

    static int subsamples(int detail) {
        return switch (detail) { case 1 -> 6; case 2 -> 5; case 3 -> 4; default -> 3; };
    }

    interface Top { double at(int bx, int bz, int step, int n); }

    static final Top MAX = (bx, bz, step, n) -> {
        n = Math.min(n, step);
        long best = Long.MIN_VALUE;
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                best = Math.max(best, Math.round(terrain(bx + ((2 * i + 1) * step) / (2 * n), bz + ((2 * j + 1) * step) / (2 * n))));
        return best;
    };

    static final Top MEDIAN = (bx, bz, step, n) -> {
        n = Math.min(n, step);
        long[] v = new long[n * n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                v[i * n + j] = Math.round(terrain(bx + ((2 * i + 1) * step) / (2 * n), bz + ((2 * j + 1) * step) / (2 * n)));
        java.util.Arrays.sort(v);
        return v[v.length - (v.length + 1) / 2];
    };

    static final Top MEAN = (bx, bz, step, n) -> {
        n = Math.min(n, step);
        double s = 0;
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                s += Math.round(terrain(bx + ((2 * i + 1) * step) / (2 * n), bz + ((2 * j + 1) * step) / (2 * n)));
        return s / (n * n);
    };

    static final Top CORNERS = (bx, bz, step, n) -> {
        n = Math.min(n, step);
        double s = 0;
        for (int i = 0; i <= n; i++)
            for (int j = 0; j <= n; j++)
                s += Math.round(terrain(bx + (i * step) / n, bz + (j * step) / n));
        return s / ((n + 1) * (n + 1));
    };

    static final Top REF = (bx, bz, step, n) -> {
        int m = Math.max(2, Math.min(step, 16));
        double s = 0;
        for (int i = 0; i < m; i++)
            for (int j = 0; j < m; j++)
                s += Math.round(terrain(bx + ((2 * i + 1) * step) / (2 * m), bz + ((2 * j + 1) * step) / (2 * m)));
        return s / (m * m);
    };

    static double[][] grid(Top top, int step, int n, int offset, int cols) {
        double[][] g = new double[cols][cols];
        for (int i = 0; i < cols; i++)
            for (int j = 0; j < cols; j++)
                g[i][j] = top.at(offset + i * step, offset + j * step, step, n);
        return g;
    }

    static double neighbourDelta(double[][] g) {
        double s = 0; long c = 0;
        for (int i = 0; i + 1 < g.length; i++)
            for (int j = 0; j + 1 < g.length; j++) {
                s += Math.abs(g[i + 1][j] - g[i][j]) + Math.abs(g[i][j + 1] - g[i][j]);
                c += 2;
            }
        return s / c;
    }

    static double meanErr(double[][] g, double[][] ref) {
        double s = 0;
        for (int i = 0; i < g.length; i++) for (int j = 0; j < g.length; j++) s += Math.abs(g[i][j] - ref[i][j]);
        return s / ((double) g.length * g.length);
    }

    static double flicker(double[][] a, double[][] b, double[][] ra, double[][] rb) {
        long bad = 0;
        for (int i = 0; i < a.length; i++)
            for (int j = 0; j < a.length; j++)
                if (Math.abs((b[i][j] - a[i][j]) - (rb[i][j] - ra[i][j])) > FLICKER) bad++;
        return (double) bad / ((double) a.length * a.length);
    }

    static double evals(String name, int n, int step) {
        n = Math.min(n, step);
        return name.equals("CORNERS") ? (n + 1.0) * (n + 1.0) : (double) n * n;
    }

    static double plains(double wx, double wz) {
        return 2 + HEIGHT.fbm2D(wx * 0.003, wz * 0.003, 5, 2.0, 0.5) * 1.5 + DETAIL.noise2D(wx * 0.02, wz * 0.02)
                + 6 * Math.abs(HEIGHT.noise2D(wx * 0.004, wz * 0.004));
    }

    static double edgeShare(int step, int quantum) {
        int cols = Math.min(PATCH / step, 64);
        long[][] g = new long[cols][cols];
        for (int i = 0; i < cols; i++)
            for (int j = 0; j < cols; j++) {
                long[] v = new long[9];
                for (int a = 0; a < 3; a++)
                    for (int b = 0; b < 3; b++)
                        v[a * 3 + b] = Math.round(plains(i * step + ((2 * a + 1) * step) / 6, j * step + ((2 * b + 1) * step) / 6));
                java.util.Arrays.sort(v);
                g[i][j] = Math.floorDiv(v[4], quantum) * quantum;
            }
        long e = 0, t = 0;
        for (int i = 0; i + 1 < cols; i++)
            for (int j = 0; j + 1 < cols; j++) {
                t += 2;
                if (g[i + 1][j] != g[i][j]) e++;
                if (g[i][j + 1] != g[i][j]) e++;
            }
        return (double) e / t;
    }

    public static void main(String[] args) {
        String[] names = {"MAX", "MEDIAN", "MEAN", "CORNERS"};
        Top[] tops = {MAX, MEDIAN, MEAN, CORNERS};
        double[] sumNb = new double[4], sumFl = new double[4], sumErr = new double[4];
        int cnt = 0;
        System.out.printf("%-6s %-8s %9s %9s %9s %7s%n", "detail", "strategy", "M1 |d|nb", "M1 err", "M2 flick", "M3 ev");
        for (int d = 2; d <= 7; d++) {
            int step = 1 << d, n = subsamples(d), cols = Math.min(PATCH / step, 64);
            double[][] ref0 = grid(REF, step, n, 0, cols), ref1 = grid(REF, step, n, step / 2, cols);
            System.out.printf("%-6d %-8s %9.2f %9s %9s %7s%n", d, "REF", neighbourDelta(ref0), "-", "-", "-");
            for (int k = 0; k < 4; k++) {
                double[][] g0 = grid(tops[k], step, n, 0, cols), g1 = grid(tops[k], step, n, step / 2, cols);
                double nb = neighbourDelta(g0), fl = flicker(g0, g1, ref0, ref1);
                if (d >= 4) { sumNb[k] += nb; sumFl[k] += fl; sumErr[k] += meanErr(g0, ref0); }
                System.out.printf("%-6d %-8s %9.2f %9.2f %8.1f%% %7.0f%n", d, names[k], nb, meanErr(g0, ref0), fl * 100, evals(names[k], n, step));
            }
            if (d >= 4) cnt++;
        }
        double nbGain = 1 - sumNb[1] / sumNb[0], flGain = 1 - sumFl[1] / sumFl[0], biasGain = 1 - sumErr[1] / sumErr[0];
        System.out.printf("detail 4..7, MEDIAN против MAX: M1 перепад %.0f%%, M1 смещение %.0f%%, M2 %.0f%%%n",
                -100 * nbGain, -100 * biasGain, -100 * flGain);
        assert nbGain >= 0.25 : "M1: перепады соседних колонок упали меньше чем на 25%: " + nbGain;
        assert biasGain >= 0.75 : "M1: смещение верха к эталону упало меньше чем на 75%: " + biasGain;
        assert flGain >= 0.10 : "M2: дрожание при сдвиге сетки упало меньше чем на 10%: " + flGain;

        double e1 = 0, e2 = 0;
        for (int d = 4; d <= 7; d++) {
            double a = edgeShare(1 << d, 1), b = edgeShare(1 << d, 2);
            e1 += a; e2 += b;
            System.out.printf("detail %d: граней на пару соседей %.0f%% -> %.0f%% (Q=2)%n", d, 100 * a, 100 * b);
        }
        assert 1 - e2 / e1 >= 0.30 : "число граней упало меньше чем на 30%: " + (1 - e2 / e1);
        System.out.println("AeroCoarseSampleSelfCheck: passed");
    }
}
