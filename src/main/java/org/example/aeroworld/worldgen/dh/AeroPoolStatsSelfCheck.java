package org.example.aeroworld.worldgen.dh;

import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AeroPoolStatsSelfCheck {

    public static void main(String[] args) throws Exception {
        AeroPoolStats s = new AeroPoolStats(true);
        s.record(3, 200_000_000L, 1_000_000_000L, 800_000_000L);
        s.record(3, 400_000_000L, 1_000_000_000L, 600_000_000L);
        String out = s.drain(10.0, 2);
        assert out != null && out.contains("tasks=2 threads=2 busy=10% (body 7% + after-body 3%)") : out;
        assert out.contains("queue wait avg 300 ms max 400 ms | after-body max 400 ms") : out;
        assert out.contains("d3 n=2 wait=300 body=700 after=300") : out;
        assert s.drain(10.0, 2) == null;

        Executor direct = Runnable::run;
        long[] body = {0};
        AeroPoolStats on = new AeroPoolStats(true);
        on.wrap(direct, 0, System.nanoTime() - 5_000_000L, body).execute(() -> {
            body[0] = 1_000_000L;
            try { Thread.sleep(3); } catch (InterruptedException e) { throw new RuntimeException(e); }
        });
        String w = on.drain(1.0, 1);
        Matcher m = Pattern.compile("d0 n=1 wait=(\\d+) body=1 after=(\\d+)").matcher(w);
        assert m.find() : w;
        assert Integer.parseInt(m.group(1)) >= 5 && Integer.parseInt(m.group(2)) >= 1 : w;

        assert new AeroPoolStats(false).wrap(direct, 0, 0L, body) == direct;

        AeroPoolStats.sample(true,  new int[]{4, 2, 6, 1, 1}, new int[]{40, 3, 10, 5, 0}, new long[]{0, 10, 100, 5, 0},   new double[]{100, 20, 4, 8, 1});
        AeroPoolStats.sample(true,  new int[]{4, 2, 6, 1, 1}, new int[]{44, 3, 10, 5, 0}, new long[]{3, 15, 400, 6, 0},   new double[]{100, 20, 4, 8, 1});
        AeroPoolStats.sample(false, new int[]{0, 2, 6, 1, 1}, new int[]{48, 3, 10, 5, 0}, new long[]{3, 20, 800, 8, 1},   new double[]{100, 20, 6, 8, 1});
        AeroPoolStats.sample(true,  new int[]{4, 2, 6, 1, 1}, new int[]{52, 3, 10, 5, 0}, new long[]{8, 30, 1100, 10, 2}, new double[]{100, 20, 6, 8, 1});
        AeroPoolStats.sampleReasons(false, true,  false, false, 55.5, 10);
        AeroPoolStats.sampleReasons(false, false, false, true,  3.0,  1200);
        AeroPoolStats.sampleReasons(true,  false, true,  true,  4.0,  1100);
        AeroPoolStats.sampleReasons(true,  false, false, false, 2.0,  7);
        long[] ring = new long[100];
        java.util.Arrays.fill(ring, 10_000_000L);
        ring[3] = ring[40] = 60_000_000L;
        double[] ts = AeroPoolStats.tickStats(ring);
        assert Math.abs(ts[0] - 11.0) < 1e-9 && Math.abs(ts[1] - 60.0) < 1e-9 && Math.abs(ts[2] - 60.0) < 1e-9 : java.util.Arrays.toString(ts);
        ring[40] = 10_000_000L;
        assert Math.abs(AeroPoolStats.tickStats(ring)[1] - 10.0) < 1e-9;
        AeroPoolStats.sampleServer(ring, 1000, 10, 0.5, 0.7);
        ring[40] = 60_000_000L;
        AeroPoolStats.sampleServer(ring, 1300, 12, 0.7, 0.9);
        AeroPoolStats p = new AeroPoolStats(true);
        p.record(3, 1_000_000L, 2_000_000L, 1_500_000L);
        String sm = p.drain(2.0, 14);
        assert sm.contains("samples=4 wg paused 25% | avg running wg=3.0 prop=2.0 render=6.0 io=1.0 lod=1.0 (all=13.0 of 14)") : sm;
        assert sm.contains("avg queue wg=46 prop=3 render=10 io=5 lod=0") : sm;
        assert sm.contains("completed/s wg=4.0 prop=10.0 render=500.0 io=2.5 lod=1.0") : sm;
        assert sm.contains("avg task ms wg=100.0 prop=20.0 render=5.0 io=8.0 lod=1.0") : sm;
        assert sm.contains("camera=25% lod-queue>1000=25% server-unhealthy=50% unexplained=25% | camera speed max=56 b/s lod queue max=1200") : sm;
        assert sm.contains("server ticks (share of samples): avg>=25ms=0% p99>=50ms=50% | avg max=11.0 ms p99 max=60.0 ms worst=60 ms | gc=300 ms in 2 runs | cpu process=60% system=80%") : sm;
        p.record(3, 1_000_000L, 2_000_000L, 1_500_000L);
        assert !p.drain(1.0, 14).contains("samples=");

        AeroPoolStats.sample(true, new int[]{9, 1, 2, 0, 0}, new int[]{50, 0, 0, 0, 0}, new long[]{0, 0, 0, 0, 0}, new double[]{100, 0, 0, 0, 0});
        String idle = new AeroPoolStats(true).drain(1.0, 14);
        assert idle != null && idle.startsWith("tasks=0 threads=14 | samples=1 wg paused 0% | avg running wg=9.0 prop=1.0 render=2.0") : idle;
        assert new AeroPoolStats(true).drain(1.0, 14) == null : "окно без задач и срезов";

        System.out.println("AeroPoolStatsSelfCheck: all checks passed");
    }
}
