package org.example.aeroworld.worldgen.dh;

import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;
import it.unimi.dsi.fastutil.longs.LongArrayList;

import java.util.ArrayList;
import java.util.List;

public final class AeroVerticalReduceSelfCheck {

    private static long seg(int minY, int maxY, int alpha) {
        return RenderDataPointUtil.createDataPoint(alpha, 100, 150, 100, maxY, minY, 15, 0, 0);
    }

    private static ColumnRenderView viewOf(long... points) {
        LongArrayList data = new LongArrayList(points);
        LongArrayList voidData = new LongArrayList(new long[]{0L});
        return ColumnRenderView.getPooled(data, voidData, points.length, 0, 0, points.length);
    }

    private static List<long[]> visibleSegments(RenderDataPointReducingList list) {
        List<long[]> out = new ArrayList<>();
        for (int node = list.getLowest(); node != RenderDataPointReducingList.NULL; node = list.getHigher(node)) {
            if (list.isIndexVisible(node)) {
                out.add(new long[]{list.getMinY(node), list.getMaxY(node), list.getAlpha(node)});
            }
        }
        return out;
    }

    private static void assertNoSpanCrossesGap(List<long[]> segs, int gapLo, int gapHi) {
        for (long[] s : segs) {
            boolean spansGap = s[0] < gapLo && s[1] > gapHi;
            assert !spansGap : "segment bridged air gap [" + gapLo + "," + gapHi + "]: " + s[0] + ".." + s[1];
        }
    }

    public static void main(String[] args) {
        try (ColumnRenderView v1 = viewOf(
                seg(400, 450, 255),
                seg(0, 100, 255))) {
            RenderDataPointReducingList list = new RenderDataPointReducingList();
            list.populate(v1, dp -> false);
            list.checkLinks();
            int air = list.getHigher(list.getLowest());
            int island = list.getHigher(air);
            assert !list.isIndexVisible(air) : "expected air gap";
            assert AeroVerticalReduce.shouldBlockGapMerge(list, island) : "must block air-gap merge";
        }

        try (ColumnRenderView v1b = viewOf(
                seg(500, 550, 255),
                seg(400, 410, 255),
                seg(0, 100, 255))) {
            RenderDataPointReducingList list = new RenderDataPointReducingList();
            list.populate(v1b, dp -> false);
            int air1 = list.getHigher(list.getLowest());
            int center = list.getHigher(air1);
            int air2 = list.getHigher(center);
            assert !AeroVerticalReduce.shouldBlockGapMerge(list, air2)
                    : "visible center between invisible nodes should not be blocked";
        }

        try (ColumnRenderView v2 = viewOf(
                seg(870, 900, 255),
                seg(600, 680, 255),
                seg(400, 450, 255),
                seg(45, 50, 180),
                seg(0, 45, 255))) {
            RenderDataPointReducingList list = new RenderDataPointReducingList();
            list.populate(v2, dp -> false);
            AeroVerticalReduce.forceReduceWithoutAirBridge(list, 3);
            list.checkLinks();
            assert list.getSizeWithoutAir() <= 3 : list.getSizeWithoutAir();
            List<long[]> segs = visibleSegments(list);
            assertNoSpanCrossesGap(segs, 50, 400);
            assertNoSpanCrossesGap(segs, 450, 600);
            assertNoSpanCrossesGap(segs, 680, 870);
            assert segs.size() == 3 : segs.size();
            assert segs.get(0)[0] == 0 && segs.get(0)[1] == 50 && segs.get(0)[2] == 255
                    : "ground+water merged keeping opaque";
            assert segs.get(1)[0] == 400 && segs.get(1)[1] == 450 : "island kept";
            assert segs.get(2)[0] == 600 && segs.get(2)[1] == 680 : "planet kept";
        }

        try (ColumnRenderView v2b = viewOf(
                seg(860, 900, 255),
                seg(600, 680, 255),
                seg(420, 470, 255),
                seg(405, 407, 255),
                seg(-10, 60, 255),
                seg(-64, -30, 255))) {
            RenderDataPointReducingList list = new RenderDataPointReducingList();
            list.populate(v2b, dp -> false);
            AeroVerticalReduce.forceReduceWithoutAirBridge(list, 4);
            list.checkLinks();
            List<long[]> segs = visibleSegments(list);
            assert segs.size() == 4 : segs.size();
            assertNoSpanCrossesGap(segs, -30, -10);
            assertNoSpanCrossesGap(segs, 60, 405);
            assertNoSpanCrossesGap(segs, 407, 420);
            assertNoSpanCrossesGap(segs, 470, 600);
            assertNoSpanCrossesGap(segs, 680, 860);
        }

        try (ColumnRenderView v3 = viewOf(
                seg(420, 450, 255),
                seg(400, 420, 255),
                seg(0, 100, 255))) {
            long one = AeroVerticalReduce.reduceToOneWithoutAirBridge(v3, dp -> false);
            assert RenderDataPointUtil.getYMin(one) == 400 : RenderDataPointUtil.getYMin(one);
            assert RenderDataPointUtil.getYMax(one) == 450 : RenderDataPointUtil.getYMax(one);
        }

        try (ColumnRenderView v4 = viewOf(seg(400, 420, 255))) {
            assert AeroVerticalReduce.reduceToOneWithoutAirBridge(v4, dp -> true) == RenderDataPointUtil.EMPTY_DATA;
        }

        System.out.println("AeroVerticalReduceSelfCheck: all checks passed (6/6)");
    }
}
