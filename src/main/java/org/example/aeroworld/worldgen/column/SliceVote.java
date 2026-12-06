package org.example.aeroworld.worldgen.column;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

public final class SliceVote {

    public record Seg<T>(int bottom, int top, T value) {}

    private SliceVote() {}

    public static <T> List<Seg<T>> carve(List<Seg<T>> segs, int lo, int hi, T fill) {
        List<Seg<T>> out = new ArrayList<>(segs.size() + 2);
        for (Seg<T> s : segs) if (s.bottom() < lo) out.add(new Seg<>(s.bottom(), Math.min(s.top(), lo), s.value()));
        out.add(new Seg<>(lo, hi, fill));
        for (Seg<T> s : segs) if (s.top() > hi) out.add(new Seg<>(Math.max(s.bottom(), hi), s.top(), s.value()));
        return out;
    }

    public static <T> List<Seg<T>> vote(List<List<Seg<T>>> cols, Function<T, Object> key, Predicate<T> empty) {
        return vote(cols, key, empty, Integer.MIN_VALUE);
    }

    public static <T> List<Seg<T>> vote(List<List<Seg<T>>> cols, Function<T, Object> key, Predicate<T> empty, int quorumBelow) {
        int[] ys = cols.stream().flatMap(List::stream).flatMapToInt(s -> java.util.stream.IntStream.of(s.bottom(), s.top()))
                .sorted().distinct().toArray();
        int[] idx = new int[cols.size()];
        List<Seg<T>> out = new ArrayList<>();
        Seg<T> run = null;
        Object runKey = null;

        for (int k = 0; k + 1 < ys.length; k++) {
            int a = ys[k];
            Map<Object, Integer> counts = new HashMap<>();
            Map<Object, T> rep = new HashMap<>();
            Object best = null;
            int bestCount = 0;
            int solid = 0;
            for (int c = 0; c < idx.length; c++) {
                List<Seg<T>> col = cols.get(c);
                while (idx[c] < col.size() && col.get(idx[c]).top() <= a) idx[c]++;
                if (idx[c] >= col.size()) continue;
                Seg<T> s = col.get(idx[c]);
                if (s.bottom() > a || empty.test(s.value())) continue;
                Object kk = key.apply(s.value());
                rep.putIfAbsent(kk, s.value());
                solid++;
                int n = counts.merge(kk, 1, Integer::sum);
                if (n > bestCount) {
                    bestCount = n;
                    best = kk;
                }
            }

            if (a < quorumBelow && 2 * solid < idx.length) best = null;
            if (best == null) {
                if (run != null) out.add(run);
                run = null;
                continue;
            }
            if (run != null && run.top() == a && Objects.equals(runKey, best)) {
                run = new Seg<>(run.bottom(), ys[k + 1], run.value());
            } else {
                if (run != null) out.add(run);
                run = new Seg<>(a, ys[k + 1], rep.get(best));
                runKey = best;
            }
        }
        if (run != null) out.add(run);
        return out;
    }

    public static <T> List<Seg<T>> quantizeTop(List<Seg<T>> segs, int below, int minTop, int quantum, Predicate<T> fluid) {
        int k = -1;
        for (int i = 0; i < segs.size(); i++) {
            Seg<T> s = segs.get(i);
            if (s.top() <= below && !fluid.test(s.value())) k = i;
        }
        if (k < 0) return segs;
        Seg<T> g = segs.get(k);
        int top = g.top() - 1;
        if (top < minTop) return segs;
        int newTop = Math.floorDiv(top, quantum) * quantum + 1;
        if (newTop == g.top()) return segs;
        int nb = Math.min(g.bottom(), newTop - 1);
        List<Seg<T>> out = new ArrayList<>(segs.size());
        for (int i = 0; i < k; i++) {
            Seg<T> s = segs.get(i);
            if (s.bottom() < nb) out.add(new Seg<>(s.bottom(), Math.min(s.top(), nb), s.value()));
        }
        out.add(new Seg<>(nb, newTop, g.value()));
        out.addAll(segs.subList(k + 1, segs.size()));
        return out;
    }

    public static <T> List<Seg<T>> unifyGround(List<List<Seg<T>>> cols, List<Seg<T>> voted, int below, int minTop,
                                               Function<T, Object> key, Predicate<T> fluid) {
        int g = groundIndex(voted, below, minTop, fluid);
        if (g < 0) return voted;
        Map<Object, Integer> counts = new HashMap<>();
        Map<Object, T> rep = new HashMap<>();
        Object best = null;
        int bestCount = 0;
        for (List<Seg<T>> col : cols) {
            int k = groundIndex(col, below, minTop, fluid);
            if (k < 0) continue;
            T v = col.get(k).value();
            Object kk = key.apply(v);
            rep.putIfAbsent(kk, v);
            int n = counts.merge(kk, 1, Integer::sum);
            if (n > bestCount) {
                bestCount = n;
                best = kk;
            }
        }
        if (best == null) return voted;
        List<Seg<T>> out = new ArrayList<>(voted);
        Seg<T> s = voted.get(g);
        out.set(g, new Seg<>(s.bottom(), s.top(), rep.get(best)));
        return out;
    }

    private static <T> int groundIndex(List<Seg<T>> segs, int below, int minTop, Predicate<T> fluid) {
        int k = -1;
        for (int i = 0; i < segs.size(); i++) {
            Seg<T> s = segs.get(i);
            if (s.top() <= below && !fluid.test(s.value())) k = i;
        }
        return k >= 0 && segs.get(k).top() - 1 >= minTop ? k : -1;
    }
}
