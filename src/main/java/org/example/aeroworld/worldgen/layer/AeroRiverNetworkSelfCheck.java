package org.example.aeroworld.worldgen.layer;

import org.example.aeroworld.worldgen.layer.AeroRiverNetwork.Cell;

public final class AeroRiverNetworkSelfCheck {

    private static boolean headwater(AeroRiverNetwork net, int i, int j) {
        for (int a = i - 1; a <= i + 1; a++) for (int b = j - 1; b <= j + 1; b++) {
            Cell n = net.cell(a, b);
            if (n.shown() && n.ti() == i && n.tj() == j) return false;
        }
        return true;
    }

    private static int[] world(AeroRiverNetwork net, java.util.function.DoubleBinaryOperator cont, Cell c) {
        double x = c.node().x(), z = c.node().z();
        for (int it = 0; it < 30; it++) {
            double[] p = net.warped(x, z);
            x += (c.node().x() - p[0]) * 0.5;
            z += (c.node().z() - p[1]) * 0.5;
        }
        return new int[]{(int) Math.round(x), (int) Math.round(z)};
    }

    private static boolean flows(AeroRiverNetwork net, java.util.function.DoubleBinaryOperator cont, int[] from, int[] to) {
        var queue = new java.util.PriorityQueue<int[]>(java.util.Comparator.comparingDouble(p -> Math.hypot(p[0] - to[0], p[1] - to[1])));
        var seen = new java.util.HashSet<Long>();
        queue.add(from);
        while (!queue.isEmpty() && seen.size() < 2_000_000) {
            int[] p = queue.poll();
            if (Math.abs(p[0] - to[0]) + Math.abs(p[1] - to[1]) <= 3) return true;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = p[0] + d[0], z = p[1] + d[1];
                if (!seen.add(((long) x << 32) | (z & 0xFFFFFFFFL))) continue;
                AeroRiverNetwork.Sample s = net.sample(x, z, cont.applyAsDouble(x, z));
                if (s.river() >= 0.5 || s.lake() >= 0.5) queue.add(new int[]{x, z});
            }
        }
        return false;
    }

    public static void main(String[] args) {
        java.util.function.DoubleBinaryOperator cont = (x, z) ->
                x / 5000.0 - 0.05 + 0.12 * Math.sin(z / 1100.0) + 0.10 * Math.sin(x / 1300.0) * Math.cos(z / 1700.0);

        AeroRiverNetwork net = new AeroRiverNetwork(12345L, cont, 0.0);
        int shown = 0, lakes = 0, ends = 0;
        for (int i = -8; i <= 8; i++) {
            for (int j = -8; j <= 8; j++) {
                Cell c = net.cell(i, j);
                if (c.lakeR() > 0) lakes++;
                if (!c.shown()) continue;
                shown++;
                Cell cur = c;
                for (int step = 0; ; step++) {
                    assert step < 60 : "путь не кончается от " + i + "," + j;
                    if (!cur.hasTarget()) {
                        assert cur.node().cont() < AeroRiverNetwork.WET || cur.lakeR() > 0 : "обрыв на суше без озера";
                        ends++;
                        break;
                    }
                    Cell next = net.cell(cur.ti(), cur.tj());
                    assert next.node().cont() < cur.node().cont() : "континентальность не убывает";
                    assert !next.hasTarget() || next.shown() : "цель показанного ребра не показана";
                    cur = next;
                }
                Cell b = net.cell(c.ti(), c.tj());
                int mx = (int) Math.round((c.node().x() + b.node().x()) / 2), mz = (int) Math.round((c.node().z() + b.node().z()) / 2);
                assert net.sample(mx, mz, cont.applyAsDouble(mx, mz)).river() > 0.99 : "нет русла на середине ребра";
                assert net.sample(mx, mz, cont.applyAsDouble(mx, mz)).valley() < 0.01 : "в русле долина должна быть полной";
            }
        }
        assert shown > 20 && lakes > 3 && ends > 5 : shown + " " + lakes + " " + ends;

        AeroRiverNetwork warped = new AeroRiverNetwork(12345L, cont);
        for (int x = -3000; x <= 12000; x += 7) {
            for (int z = -3000; z <= 3000; z += 211) {
                AeroRiverNetwork.Sample s = warped.sample(x, z, cont.applyAsDouble(x, z));
                assert s.river() >= 0 && s.river() <= 1 && s.lake() >= 0 && s.lake() <= 1;
                assert s.deep() >= 0 && s.deep() <= s.lake() : "deep выходит за lake";
                assert s.valley() >= 0 && s.valley() <= 1 : "valley вне 0..1";
                assert s.equals(warped.sample(x, z, cont.applyAsDouble(x, z))) : "недетерминировано";
            }
        }
        assert warped.sample(0, 0, 0.0).river() == new AeroRiverNetwork(12345L, cont).sample(0, 0, 0.0).river() : "seed -> один результат";

        int connected = 0;
        for (int i = -8; i <= 8 && connected < 6; i++) {
            for (int j = -8; j <= 8 && connected < 6; j++) {
                Cell c = warped.cell(i, j);
                if (!c.shown() || !headwater(warped, i, j)) continue;
                assert c.lakeR() > 0 : "исток без водоёма " + i + "," + j;
                Cell end = c;
                while (end.hasTarget()) end = warped.cell(end.ti(), end.tj());
                assert flows(warped, cont, world(warped, cont, c), world(warped, cont, end)) : "река прервана " + i + "," + j;
                connected++;
            }
        }
        assert connected > 0 : "нет истоков для проверки";

        java.util.function.DoubleBinaryOperator hilly = (x, z) -> 0.30 + 0.25 * Math.sin(x / 900.0) * Math.sin(z / 1000.0);
        AeroRiverNetwork basins = new AeroRiverNetwork(777L, hilly);
        int sinks = 0, deepLakes = 0, centres = 0;
        for (int i = -40; i <= 40; i++) {
            for (int j = -40; j <= 40; j++) {
                Cell c = basins.cell(i, j);
                if (c.lakeR() > 0 && !c.hasTarget()) sinks++;
                if (!c.deep()) continue;
                assert !c.hasTarget() && c.lakeR() >= 130 : "глубокое озеро не сток-озеро";
                deepLakes++;
                int ncx = (int) Math.floor(c.node().x() / 16), ncz = (int) Math.floor(c.node().z() / 16);
                int found = 0;
                for (int cx = ncx - 20; cx <= ncx + 20; cx++) {
                    for (int cz = ncz - 20; cz <= ncz + 20; cz++) {
                        int[] centre = basins.deepLakeCentre(cx, cz);
                        if (centre == null) continue;
                        found++;
                        AeroRiverNetwork.Sample at = basins.sample(centre[0], centre[1], hilly.applyAsDouble(centre[0], centre[1]));
                        assert at.deep() > 0.99 : "центр озера не на дне чаши: " + at.deep();
                        centres += 1;
                    }
                }
                assert found >= 1 : "у глубокого озера нет центра в окне чанков";
            }
        }
        assert sinks > 20 && deepLakes >= 1 && deepLakes <= sinks / 2 : sinks + " " + deepLakes;

        assert AeroRiverNetwork.isChannel(0.8, 0.0, -5, 0) : "русло";
        assert !AeroRiverNetwork.isChannel(0.8, 0.0, 3, 0) : "суша над рекой (долина без воды)";
        assert !AeroRiverNetwork.isChannel(0.3, 0.0, -5, 0) : "слабая река: берег русла";
        assert !AeroRiverNetwork.isChannel(0.6, 0.9, -5, 0) : "чаша озера";
        int channels = 0;
        for (int x = 0; x < 6000; x += 16) for (int z = -6000; z < 6000; z += 16) {
            AeroRiverNetwork.Sample sm = net.sample(x, z, cont.applyAsDouble(x, z));
            if (!AeroRiverNetwork.isChannel(sm.river(), sm.lake(), -5, 0)) continue;
            channels++;
            assert sm.river() >= AeroRiverNetwork.RIVER_BIOME_MIN && sm.lake() < sm.river() : "русло только по реке";
        }
        assert channels > 0 : "на синтетической карте есть русла";
        System.out.println("AeroRiverNetworkSelfCheck: all checks passed (shown=" + shown + ", lakes=" + lakes + ", ends=" + ends
                + ", sinks=" + sinks + ", deepLakes=" + deepLakes + ", centres=" + centres + ")");
    }
}
