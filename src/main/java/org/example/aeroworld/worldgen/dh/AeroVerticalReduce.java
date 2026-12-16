package org.example.aeroworld.worldgen.dh;

import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;

import java.util.function.LongPredicate;

public final class AeroVerticalReduce {

    private AeroVerticalReduce() {}

    public static boolean shouldBlockGapMerge(RenderDataPointReducingList list, int higher) {
        if (list.isModel(higher)) {
            return true;
        }
        int center = list.getLower(higher);
        return center != RenderDataPointReducingList.NULL && !list.isIndexVisible(center);
    }

    public static void forceReduceWithoutAirBridge(RenderDataPointReducingList list, int target) {
        while (list.getSizeWithoutAir() > target && mergeTouchingVisiblePair(list)) {
        }
        while (list.getSizeWithoutAir() > target) {
            int drop = findSmallestVisible(list);
            if (drop == RenderDataPointReducingList.NULL) {
                break;
            }
            list.setAlpha(drop, 0);
            list.setSizeWithoutAir(list.getSizeWithoutAir() - 1);
        }
    }

    public static long reduceToOneWithoutAirBridge(ColumnRenderView view, LongPredicate isModel) {
        int size = view.size;
        if (size <= 0) {
            return RenderDataPointUtil.EMPTY_DATA;
        }
        long highest = RenderDataPointUtil.EMPTY_DATA;
        int highestMax = Integer.MIN_VALUE;
        for (int i = 0; i < size; i++) {
            long dp = view.get(i);
            if (RenderDataPointReducingList.isDataVisible(dp) && !isModel.test(dp)) {
                int yMax = RenderDataPointUtil.getYMax(dp);
                if (highest == RenderDataPointUtil.EMPTY_DATA || yMax > highestMax) {
                    highest = dp;
                    highestMax = yMax;
                }
            }
        }
        if (highest == RenderDataPointUtil.EMPTY_DATA) {
            return RenderDataPointUtil.EMPTY_DATA;
        }
        int minY = RenderDataPointUtil.getYMin(highest);
        boolean extended;
        do {
            extended = false;
            for (int i = 0; i < size; i++) {
                long dp = view.get(i);
                if (RenderDataPointReducingList.isDataVisible(dp) && !isModel.test(dp)) {
                    int yMax = RenderDataPointUtil.getYMax(dp);
                    int yMin = RenderDataPointUtil.getYMin(dp);
                    if (yMax == minY && yMin < minY) {
                        minY = yMin;
                        extended = true;
                    }
                }
            }
        } while (extended);
        return RenderDataPointUtil.setYMin(highest, minY);
    }

    private static boolean mergeTouchingVisiblePair(RenderDataPointReducingList list) {
        for (int node = list.getSmallest(); node != RenderDataPointReducingList.NULL; node = list.getBigger(node)) {
            if (!list.isIndexVisible(node)) {
                continue;
            }
            int higher = list.getHigher(node);
            if (higher != RenderDataPointReducingList.NULL && list.isIndexVisible(higher)) {
                mergeAdjacent(list, node, higher);
                return true;
            }
            int lower = list.getLower(node);
            if (lower != RenderDataPointReducingList.NULL && list.isIndexVisible(lower)) {
                mergeAdjacent(list, lower, node);
                return true;
            }
        }
        return false;
    }

    private static void mergeAdjacent(RenderDataPointReducingList list, int lower, int higher) {
        if (list.getAlpha(lower) > list.getAlpha(higher) && !list.isModel(lower)) {
            list.setMaxY(lower, list.getMaxY(higher));
            list.resortSize(lower);
            list.remove(higher);
        } else if (!list.isModel(higher)) {
            list.setMinY(higher, list.getMinY(lower));
            list.resortSize(higher);
            list.remove(lower);
        } else {
            list.setMaxY(lower, list.getMaxY(higher));
            list.resortSize(lower);
            list.remove(higher);
        }
    }

    private static int findSmallestVisible(RenderDataPointReducingList list) {
        for (int node = list.getSmallest(); node != RenderDataPointReducingList.NULL; node = list.getBigger(node)) {
            if (list.isIndexVisible(node)) {
                return node;
            }
        }
        return RenderDataPointReducingList.NULL;
    }
}
