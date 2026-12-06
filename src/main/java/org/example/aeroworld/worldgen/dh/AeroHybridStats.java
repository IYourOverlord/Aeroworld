package org.example.aeroworld.worldgen.dh;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AeroHybridStats {

    public static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("aeroworld.dhstats", "true"));

    public enum Branch { COARSE, PHASE1, PHASE2_REAL, REAL_FIRST, OUTSIDE_FEATURES, REAL_UNAVAILABLE }

    public enum RegenGate { NO_QUEUE, REGEN_OFF, COARSE_WAITING, PROCEED }

    public enum QueueGate { OPEN, CHUNK_UPDATES_FULL, QUEUE_FULL, OTHER }

    private static final Logger LOG = LoggerFactory.getLogger("AeroWorld-HybridStats");
    private static final Branch[] BRANCHES = Branch.values();
    private static final int B = BRANCHES.length;
    private static final int TRACK_CAP = 500_000;
    private static final int MAX_DETAIL = 16;
    private static final long REPORT_INTERVAL_MS = 30_000L;
    private static final int SAMPLE_LIMIT = 10;

    private static final ConcurrentHashMap<Long, Integer> LAST_BRANCH = new ConcurrentHashMap<>();
    private static final AtomicLongArray FIRST = new AtomicLongArray(B);
    private static final AtomicLongArray REPEAT = new AtomicLongArray(B * B);
    private static final AtomicLong UNTRACKED = new AtomicLong();

    private static final AtomicLongArray ANALYTIC_CALLS = new AtomicLongArray(MAX_DETAIL);
    private static final AtomicLongArray ANALYTIC_NS = new AtomicLongArray(MAX_DETAIL);

    private static final AtomicLong REAL_CALLS = new AtomicLong();
    private static final AtomicLong REAL_FAILED = new AtomicLong();
    private static final AtomicLong REAL_NS = new AtomicLong();
    private static final AtomicLong REAL_MAX_NS = new AtomicLong();
    private static final AtomicInteger REAL_IN_FLIGHT = new AtomicInteger();

    private static final AtomicLong LEAF_STARTS = new AtomicLong();
    private static final AtomicLong LEAF_WITH_COARSE = new AtomicLong();
    private static final AtomicLong LEAF_WITH_ANCESTOR = new AtomicLong();
    private static final AtomicLong COARSE_WAITING_SUM = new AtomicLong();
    private static final AtomicInteger SAMPLES = new AtomicInteger();

    private static final ConcurrentHashMap<Long, Long> PHASE1_AT = new ConcurrentHashMap<>();
    private static final long STUCK_AFTER_MS = 60_000L;
    private static final int STUCK_SAMPLES = 5;

    private static final AtomicLong REGEN_TRY = new AtomicLong();
    private static final AtomicLongArray REGEN_GATE = new AtomicLongArray(RegenGate.values().length);
    private static final AtomicLongArray CAN_QUEUE = new AtomicLongArray(QueueGate.values().length);
    private static final AtomicLong QUEUE_WAITING_SUM = new AtomicLong();
    private static final AtomicLong QUEUE_CHECKS = new AtomicLong();
    private static final AtomicLong QUEUE_MAX = new AtomicLong();
    private static final AtomicLong UNSAVED_AT_LIMIT = new AtomicLong();
    private static final AtomicLong UNSAVED_MAX = new AtomicLong();
    private static final AtomicLong REMAINING_LAST_LOG_MS = new AtomicLong();
    private static final long REMAINING_LOG_INTERVAL_MS = 5_000L;

    private static final AtomicLong NEXT_REPORT_MS = new AtomicLong(System.currentTimeMillis() + REPORT_INTERVAL_MS);

    private AeroHybridStats() {}

    static long key(int dim, int detailLevel, int lodX, int lodZ) {
        return ((long) (dim & 0xF) << 60) | ((long) (detailLevel & 0xF) << 56)
                | ((long) (lodX & 0xFFFFFFF) << 28) | (lodZ & 0xFFFFFFFL);
    }

    private static final ConcurrentHashMap<String, Integer> DIM_INDEX = new ConcurrentHashMap<>();
    private static final String[] DIM_NAMES = new String[16];
    private static final AtomicInteger DIM_SEQ = new AtomicInteger();
    private static final ConcurrentHashMap<Integer, java.util.function.BiFunction<Integer, Integer, String>> PROBES = new ConcurrentHashMap<>();

    public static int dimIndex(String dimension) {
        return DIM_INDEX.computeIfAbsent(dimension, d -> {
            int i = Math.min(DIM_SEQ.getAndIncrement(), 15);
            DIM_NAMES[i] = DIM_NAMES[i] == null ? d : DIM_NAMES[i] + "+" + d;
            return i;
        });
    }

    public static void registerStuckProbe(int dim, java.util.function.BiFunction<Integer, Integer, String> probe) {
        PROBES.put(dim, probe);
    }

    public static void onSection(int dim, int detailLevel, int lodX, int lodZ, Branch branch) {
        if (!ENABLED) return;
        if (LAST_BRANCH.size() >= TRACK_CAP) {
            UNTRACKED.incrementAndGet();
            return;
        }
        long k = key(dim, detailLevel, lodX, lodZ);
        if (branch == Branch.PHASE1) PHASE1_AT.putIfAbsent(k, System.currentTimeMillis());
        else PHASE1_AT.remove(k);
        Integer prev = LAST_BRANCH.put(k, branch.ordinal());
        if (prev == null) FIRST.incrementAndGet(branch.ordinal());
        else REPEAT.incrementAndGet(prev * B + branch.ordinal());
        maybeReport();
    }

    public static void onRegenTry() {
        if (!ENABLED) return;
        REGEN_TRY.incrementAndGet();
        maybeReport();
    }

    public static void onRegenGate(RegenGate gate) {
        if (ENABLED) REGEN_GATE.incrementAndGet(gate.ordinal());
    }

    public static void onCanQueue(QueueGate gate, int waiting, int max) {
        if (!ENABLED) return;
        CAN_QUEUE.incrementAndGet(gate.ordinal());
        if (waiting >= 0) {
            QUEUE_CHECKS.incrementAndGet();
            QUEUE_WAITING_SUM.addAndGet(waiting);
            QUEUE_MAX.set(max);
        }
        maybeReport();
    }

    public static void onUnsaved(int unsaved, int max) {
        if (!ENABLED) return;
        if (unsaved >= max) UNSAVED_AT_LIMIT.incrementAndGet();
        UNSAVED_MAX.accumulateAndGet(unsaved, Math::max);
    }

    public static void onRemaining(long estimate, int queuedChunks, int waiting, int inProgress) {
        if (!ENABLED) return;
        long now = System.currentTimeMillis();
        long last = REMAINING_LAST_LOG_MS.get();
        if (now - last < REMAINING_LOG_INTERVAL_MS || !REMAINING_LAST_LOG_MS.compareAndSet(last, now)) return;
        LOG.info("[Remaining] left={} (estimate={} + queued chunks={}) | waiting tasks={} inProgress={}",
                estimate + queuedChunks, estimate, queuedChunks, waiting, inProgress);
    }

    public static void onAnalytic(int detailLevel, long nanos) {
        if (!ENABLED) return;
        int d = Math.min(detailLevel, MAX_DETAIL - 1);
        ANALYTIC_CALLS.incrementAndGet(d);
        ANALYTIC_NS.addAndGet(d, nanos);
    }

    public static CompletableFuture<Void> timeReal(CompletableFuture<Void> future) {
        if (!ENABLED) return future;
        long t0 = System.nanoTime();
        REAL_IN_FLIGHT.incrementAndGet();
        future.whenComplete((v, err) -> {
            long ns = System.nanoTime() - t0;
            REAL_IN_FLIGHT.decrementAndGet();
            REAL_CALLS.incrementAndGet();
            if (err != null) REAL_FAILED.incrementAndGet();
            REAL_NS.addAndGet(ns);
            REAL_MAX_NS.accumulateAndGet(ns, Math::max);
        });
        return future;
    }

    public static void onLeafStart(int coarseWaiting, int ancestorWaiting, int sectionX, int sectionZ) {
        if (!ENABLED) return;
        LEAF_STARTS.incrementAndGet();
        COARSE_WAITING_SUM.addAndGet(coarseWaiting);
        if (coarseWaiting > 0) LEAF_WITH_COARSE.incrementAndGet();
        if (ancestorWaiting > 0) {
            LEAF_WITH_ANCESTOR.incrementAndGet();
            if (SAMPLES.getAndIncrement() < SAMPLE_LIMIT) {
                LOG.info("[Order] leaf 6*{},{} started while {} covering coarse task(s) still waiting ({} coarse waiting total)",
                        sectionX, sectionZ, ancestorWaiting, coarseWaiting);
            }
        }
        maybeReport();
    }

    private static void maybeReport() {
        long now = System.currentTimeMillis();
        long next = NEXT_REPORT_MS.get();
        if (now < next || !NEXT_REPORT_MS.compareAndSet(next, now + REPORT_INTERVAL_MS)) return;
        report();
    }

    private static void report() {
        StringBuilder rep = new StringBuilder();
        for (int p = 0; p < B; p++) {
            for (int c = 0; c < B; c++) {
                long n = REPEAT.get(p * B + c);
                if (n > 0) rep.append(' ').append(BRANCHES[p]).append("->").append(BRANCHES[c]).append('=').append(n);
            }
        }
        StringBuilder first = new StringBuilder();
        for (int i = 0; i < B; i++) first.append(' ').append(BRANCHES[i]).append('=').append(FIRST.get(i));
        LOG.info("[Repeats] tracked={} untracked={} | first:{} | repeat(prev->now):{}",
                LAST_BRANCH.size(), UNTRACKED.get(), first, rep.length() == 0 ? " none" : rep);

        StringBuilder rg = new StringBuilder();
        for (RegenGate g : RegenGate.values()) rg.append(' ').append(g).append('=').append(REGEN_GATE.get(g.ordinal()));
        StringBuilder cq = new StringBuilder();
        for (QueueGate g : QueueGate.values()) cq.append(' ').append(g).append('=').append(CAN_QUEUE.get(g.ordinal()));
        long checks = QUEUE_CHECKS.get();
        LOG.info("[Regen] tryQueueRegeneration={} | queueRegeneration gates:{} | canQueueRetrievalNow:{} | avg waiting={} of max={} | unsaved>=max at entry={} (max unsaved seen={})",
                REGEN_TRY.get(), rg, cq,
                checks == 0 ? "?" : String.format(java.util.Locale.ROOT, "%.0f", QUEUE_WAITING_SUM.get() / (double) checks), QUEUE_MAX.get(),
                UNSAVED_AT_LIMIT.get(), UNSAVED_MAX.get());

        reportStuck(System.currentTimeMillis());

        long starts = LEAF_STARTS.get();
        LOG.info("[Order] leaf starts={} | with any coarse waiting={}% (avg {} waiting) | with own coarse ancestor waiting={}%",
                starts, pct(LEAF_WITH_COARSE.get(), starts),
                starts == 0 ? "0" : String.format(java.util.Locale.ROOT, "%.1f", COARSE_WAITING_SUM.get() / (double) starts),
                pct(LEAF_WITH_ANCESTOR.get(), starts));

        long calls = REAL_CALLS.get();
        double avgMs = calls == 0 ? 0 : REAL_NS.get() / 1e6 / calls;
        StringBuilder an = new StringBuilder();
        for (int d = 0; d < MAX_DETAIL; d++) {
            long n = ANALYTIC_CALLS.get(d);
            if (n > 0) an.append(String.format(java.util.Locale.ROOT, " d%d=%.1fms(n=%d)", d, ANALYTIC_NS.get(d) / 1e6 / n, n));
        }
        Runtime rt = Runtime.getRuntime();
        LOG.info("[Real] leaves={} failed={} inFlight={} avg={}ms/leaf (~{}ms/chunk, 16 chunks per leaf) max={}ms | analytic avg:{} | heap {}MB/{}MB",
                calls, REAL_FAILED.get(), REAL_IN_FLIGHT.get(),
                String.format(java.util.Locale.ROOT, "%.0f", avgMs), String.format(java.util.Locale.ROOT, "%.0f", avgMs / 16),
                REAL_MAX_NS.get() / 1_000_000L, an.length() == 0 ? " none" : an,
                (rt.totalMemory() - rt.freeMemory()) >> 20, rt.maxMemory() >> 20);
    }

    private static void reportStuck(long nowMs) {
        int stuck = 0;
        long[] oldestKey = new long[STUCK_SAMPLES];
        long[] oldestAt = new long[STUCK_SAMPLES];
        int filled = 0;
        for (var e : PHASE1_AT.entrySet()) {
            long at = e.getValue();
            if (nowMs - at < STUCK_AFTER_MS) continue;
            stuck++;
            int i = filled;
            if (filled < STUCK_SAMPLES) filled++;
            else if (at >= oldestAt[STUCK_SAMPLES - 1]) continue;
            else i = STUCK_SAMPLES - 1;
            while (i > 0 && oldestAt[i - 1] > at) { oldestAt[i] = oldestAt[i - 1]; oldestKey[i] = oldestKey[i - 1]; i--; }
            oldestAt[i] = at;
            oldestKey[i] = e.getKey();
        }
        if (stuck == 0 && PHASE1_AT.isEmpty()) return;
        LOG.info("[Stuck] phase1 waiting={} (older than {}s: {})", PHASE1_AT.size(), STUCK_AFTER_MS / 1000, stuck);
        for (int i = 0; i < filled; i++) {
            int dim = (int) (oldestKey[i] >>> 60);
            int x = decodeCoord(oldestKey[i] >> 28), z = decodeCoord(oldestKey[i]);
            String extra = "";
            var probe = PROBES.get(dim);
            try { if (probe != null) extra = " " + probe.apply(x, z); } catch (Throwable t) { extra = " probe failed: " + t; }
            LOG.info("[Stuck]   {} leaf 6*{},{} waiting {}s{}", DIM_NAMES[dim], x, z, (nowMs - oldestAt[i]) / 1000, extra);
        }
    }

    static int decodeCoord(long packed) {
        return ((int) (packed & 0xFFFFFFFL) << 4) >> 4;
    }

    private static String pct(long part, long total) {
        return total == 0 ? "0" : String.format(java.util.Locale.ROOT, "%.1f", 100.0 * part / total);
    }

    static int stuckCount(long nowMs) {
        int n = 0;
        for (long at : PHASE1_AT.values()) if (nowMs - at >= STUCK_AFTER_MS) n++;
        return n;
    }
    static int phase1Waiting() { return PHASE1_AT.size(); }
    static long firstCount(Branch b) { return FIRST.get(b.ordinal()); }
    static long repeatCount(Branch prev, Branch now) { return REPEAT.get(prev.ordinal() * B + now.ordinal()); }
}
