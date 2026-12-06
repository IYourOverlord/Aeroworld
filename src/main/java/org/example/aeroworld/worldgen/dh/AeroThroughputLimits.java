package org.example.aeroworld.worldgen.dh;

import org.example.aeroworld.command.GenOptState;
import org.example.aeroworld.config.AeroWorldConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;

public class AeroThroughputLimits {

    private static final Logger LOGGER = LoggerFactory.getLogger(AeroThroughputLimits.class);

    public static int realRadiusBlocks() {
        try {
            return AeroWorldConfig.DH_REAL_CHUNK_RADIUS.get() << 4;
        } catch (IllegalStateException | NullPointerException e) {
            return 0;
        }
    }

    public static final int SECTIONS_PER_CHUNK = 131;

    public static final boolean TWO_PHASE = Boolean.getBoolean("aeroworld.dhTwoPhase");

    public static final int REAL_LEAF_CAP = Math.max(0, Integer.getInteger("aeroworld.dhRealLeafCap", 0));

    public static final int RENDER_LOADER_PRIORITY = Math.max(1, Math.min(10, Integer.getInteger("aeroworld.dhRenderLoaderPriority", 6)));

    public static final int WORLD_GEN_BORDER = Math.max(0, Math.min(8, Integer.getInteger("aeroworld.dhBorder", 0)));

    public static final int QUEUE_SCALE = 4;
    public static final int IN_FLIGHT_SCALE = 4;
    public static final int DEFAULT_RENDER_YIELD_QUEUE = 2500;
    public static final int GENOPT_SCALE = 2;
    public static final int GENOPT_YIELD_SCALE = 8;

    public static int inFlightScale() {
        return GenOptState.active ? IN_FLIGHT_SCALE * GENOPT_SCALE : IN_FLIGHT_SCALE;
    }

    public static int queueScale() {
        return GenOptState.active ? QUEUE_SCALE * GENOPT_SCALE : QUEUE_SCALE;
    }

    public static int renderYieldLimit() {
        return GenOptState.active ? renderYieldQueue() * GENOPT_YIELD_SCALE : renderYieldQueue();
    }

    public static int renderYieldQueue() {
        try {
            return AeroWorldConfig.DH_RENDER_YIELD_QUEUE.get();
        } catch (IllegalStateException | NullPointerException e) {
            return DEFAULT_RENDER_YIELD_QUEUE;
        }
    }
    public static final int SAVE_DELAY_MS = Math.max(250, Math.min(30000, Integer.getInteger("aeroworld.dhSaveDelayMs", 1000)));
    public static final String SQLITE_SYNC = "NORMAL";

    public static int distantHorizonsThreadCount() {
        try {
            var configs = com.seibel.distanthorizons.api.DhApi.Delayed.configs;
            if (configs != null) {
                Object val = configs.multiThreading().threadCount().getValue();
                if (val instanceof Integer i && i > 0) return i;
            }
        } catch (Throwable ignored) {}
        return Math.max(1, Runtime.getRuntime().availableProcessors());
    }

    private final AtomicLong totalChunksGenerated = new AtomicLong(0);
    private final AtomicLong windowChunksGenerated = new AtomicLong(0);

    private volatile long windowStartTime = System.currentTimeMillis();

    private final AeroLeafSlots realSlots = new AeroLeafSlots();
    private final AeroPoolStats poolStats = new AeroPoolStats(AeroPoolStats.ENABLED_BY_FLAG);
    { if (AeroPoolStats.ENABLED_BY_FLAG) AeroExecutorSampler.startOnce(); }
    private final AtomicLong windowRealDeclined = new AtomicLong();
    private final AtomicLong totalRealDone = new AtomicLong();
    private final AtomicLong windowRealDone = new AtomicLong();
    private final AtomicLong windowRealNs = new AtomicLong();

    public CompletableFuture<Void> trackRealLeaf(CompletableFuture<Void> future) {
        return startRealLeaf(0, () -> future);
    }

    public CompletableFuture<Void> startRealLeaf(int cap, Supplier<CompletableFuture<Void>> start) {
        if (!realSlots.tryAcquire(cap)) {
            windowRealDeclined.incrementAndGet();
            return null;
        }
        long t0 = System.nanoTime();
        CompletableFuture<Void> future;
        try {
            future = start.get();
        } catch (Throwable t) {
            realSlots.release();
            throw t;
        }
        future.whenComplete((v, err) -> {
            realSlots.release();
            totalRealDone.incrementAndGet();
            windowRealDone.incrementAndGet();
            windowRealNs.addAndGet(System.nanoTime() - t0);
            checkReport();
        });
        return future;
    }

    private static final int MAX_DETAIL_TRACKED = 16;
    private final AtomicLongArray windowDetailTasks = new AtomicLongArray(MAX_DETAIL_TRACKED);
    private final AtomicLongArray windowDetailNs = new AtomicLongArray(MAX_DETAIL_TRACKED);

    public Executor timedExecutor(Executor executor, int detailLevel, long submitNs, long[] body) {
        return poolStats.wrap(executor, detailLevel, submitNs, body);
    }

    public void recordAnalyticTask(int detailLevel, long computeNanos) {
        int d = Math.max(0, Math.min(detailLevel, MAX_DETAIL_TRACKED - 1));
        windowDetailTasks.incrementAndGet(d);
        windowDetailNs.addAndGet(d, computeNanos);
    }

    private String drainAnalyticSummary(double elapsedSec) {
        StringBuilder sb = new StringBuilder();
        for (int d = 0; d < MAX_DETAIL_TRACKED; d++) {
            long n = windowDetailTasks.getAndSet(d, 0);
            long ns = windowDetailNs.getAndSet(d, 0);
            if (n == 0) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append('d').append(d).append(' ').append(n).append(" (")
                    .append(String.format(java.util.Locale.ROOT, "%.1f", elapsedSec > 0 ? n / elapsedSec : 0.0))
                    .append("/s, ").append(ns / 1_000_000L / n).append(" ms)");
        }
        return sb.length() == 0 ? "none" : sb.toString();
    }

    public void recordChunksGenerated(int chunks) {
        totalChunksGenerated.addAndGet(chunks);
        windowChunksGenerated.addAndGet(chunks);
        checkReport();
    }

    public void onTaskStart() {
        checkReport();
    }

    private void checkReport() {
        long now = System.currentTimeMillis();
        long intervalSec = AeroWorldConfig.DH_THROUGHPUT_LOG_INTERVAL_SEC != null
                ? AeroWorldConfig.DH_THROUGHPUT_LOG_INTERVAL_SEC.get()
                : 30;
        long intervalMs = Math.max(5000L, intervalSec * 1000L);

        if (now - windowStartTime >= intervalMs) {
            synchronized (this) {
                if (now - windowStartTime >= intervalMs) {
                    long elapsedMs = now - windowStartTime;
                    long chunks = windowChunksGenerated.getAndSet(0);
                    windowStartTime = now;

                    double elapsedSec = elapsedMs / 1000.0;
                    long sections = chunks * SECTIONS_PER_CHUNK;
                    double sectionsPerSec = elapsedSec > 0 ? (sections / elapsedSec) : 0.0;
                    double chunksPerSec = elapsedSec > 0 ? (chunks / elapsedSec) : 0.0;

                    long realDone = windowRealDone.getAndSet(0);
                    long realNs = windowRealNs.getAndSet(0);
                    LOGGER.info("[AeroWorld DH SeedGen] Throughput: {} chunks ({} chunks/s, {} sections/s) over last {}s | Total chunks: {} | real leaves: {} done ({}/s, avg {} ms), inFlight={}, total={}, declined={} | analytic tasks by detail: {}",
                            chunks,
                            String.format(java.util.Locale.ROOT, "%.1f", chunksPerSec),
                            String.format(java.util.Locale.ROOT, "%.1f", sectionsPerSec),
                            String.format(java.util.Locale.ROOT, "%.1f", elapsedSec),
                            totalChunksGenerated.get(),
                            realDone,
                            String.format(java.util.Locale.ROOT, "%.1f", elapsedSec > 0 ? realDone / elapsedSec : 0.0),
                            realDone == 0 ? 0 : realNs / 1_000_000L / realDone,
                            realSlots.get(), totalRealDone.get(), windowRealDeclined.getAndSet(0),
                            drainAnalyticSummary(elapsedSec));
                    String pool = poolStats.drain(elapsedSec, distantHorizonsThreadCount());
                    if (pool != null) LOGGER.info("[AeroWorld DH SeedGen] Pool: {}", pool);
                    String gen = AeroGenStageStats.ENABLED ? AeroGenStageStats.drain(elapsedSec) : null;
                    if (gen != null) LOGGER.info("[AeroWorld DH SeedGen] GenStages: {}", gen);
                    String prop = AeroPropStats.ENABLED ? AeroPropStats.drain(elapsedSec) : null;
                    if (prop != null) LOGGER.info("[AeroWorld DH SeedGen] Prop: {}", prop);
                    String adj = AeroAdjReadStats.ENABLED ? AeroAdjReadStats.drain(elapsedSec) : null;
                    if (adj != null) LOGGER.info("[AeroWorld DH SeedGen] AdjRead: {}", adj);
                    String reload = AeroReloadStats.ENABLED ? AeroReloadStats.drain(elapsedSec) : null;
                    if (reload != null) LOGGER.info("[AeroWorld DH SeedGen] Reload: {}", reload);
                    String coalesce = AeroReloadCoalescer.ENABLED ? AeroReloadCoalescer.drainStats(elapsedSec) : null;
                    if (coalesce != null) LOGGER.info("[AeroWorld DH SeedGen] ReloadCoalesce: {}", coalesce);
                }
            }
        }
    }

    public long getTotalChunksGenerated() {
        return totalChunksGenerated.get();
    }


    private static final Logger GATE_LOGGER = LoggerFactory.getLogger("AeroWorld-GateDiagnostics");
    private static final long GATE_REPORT_INTERVAL_MS = 5000L;

    static {
        int cores = Runtime.getRuntime().availableProcessors();
        int dhThreads = distantHorizonsThreadCount();
        GATE_LOGGER.info("[Environment] availableProcessors={} distantHorizonsThreadCount={} saveDelayMs={} realLeafCap={} renderLoaderPriority={} reloadQuietMs={} reloadHoldMs={} reloadExemptBelowDetail={} " +
                        "(DH runs ~5-6 pools at this size each: WorldGen/UpdatePropagator/RenderLoader/IO/LODBuilder)",
                cores, dhThreads, SAVE_DELAY_MS, REAL_LEAF_CAP, RENDER_LOADER_PRIORITY,
                AeroReloadCoalescer.QUIET_MS, AeroReloadCoalescer.HOLD_MS, AeroReloadCoalescer.EXEMPT_BELOW_DETAIL);
    }

    private static final AtomicLong renderGateChecks = new AtomicLong(0);
    private static final AtomicLong renderGateBlocks = new AtomicLong(0);
    private static final AtomicInteger renderGateLastQueueSize = new AtomicInteger(0);
    private static final AtomicInteger renderGateMaxQueueSize = new AtomicInteger(0);

    private static final AtomicLong backlogGateChecks = new AtomicLong(0);
    private static final AtomicLong backlogGateBlocks = new AtomicLong(0);
    private static final AtomicInteger backlogGateLastInProgress = new AtomicInteger(0);
    private static final AtomicInteger backlogGateMaxInProgress = new AtomicInteger(0);
    private static volatile int backlogGateLastAllowed = 0;

    private static volatile long gateReportWindowStart = System.currentTimeMillis();

    public static void recordRenderGateCheck(boolean blocked, int queueSize) {
        renderGateChecks.incrementAndGet();
        if (blocked) renderGateBlocks.incrementAndGet();
        renderGateLastQueueSize.set(queueSize);
        renderGateMaxQueueSize.updateAndGet(prev -> Math.max(prev, queueSize));
        reportGatesIfDue();
    }

    public static void recordBacklogGateCheck(boolean blocked, int inProgress, int allowed) {
        backlogGateChecks.incrementAndGet();
        if (blocked) backlogGateBlocks.incrementAndGet();
        backlogGateLastInProgress.set(inProgress);
        backlogGateMaxInProgress.updateAndGet(prev -> Math.max(prev, inProgress));
        backlogGateLastAllowed = allowed;
        reportGatesIfDue();
    }

    private static final java.util.concurrent.atomic.AtomicBoolean RENDER_PRIORITY_LOGGED = new java.util.concurrent.atomic.AtomicBoolean();

    public static void logRenderLoaderPriorityOnce(int dhPriority) {
        if (RENDER_PRIORITY_LOGGED.compareAndSet(false, true)) {
            GATE_LOGGER.info("[AeroWorld DH] RenderLoaderPriority active: dh={} aeroworld={}", dhPriority, RENDER_LOADER_PRIORITY);
        }
    }

    private static void reportGatesIfDue() {
        long now = System.currentTimeMillis();
        if (now - gateReportWindowStart < GATE_REPORT_INTERVAL_MS) return;

        synchronized (AeroThroughputLimits.class) {
            if (now - gateReportWindowStart < GATE_REPORT_INTERVAL_MS) return;
            gateReportWindowStart = now;

            long rChecks = renderGateChecks.getAndSet(0);
            long rBlocks = renderGateBlocks.getAndSet(0);
            long bChecks = backlogGateChecks.getAndSet(0);
            long bBlocks = backlogGateBlocks.getAndSet(0);

            double rBlockedPct = rChecks > 0 ? (100.0 * rBlocks / rChecks) : 0.0;
            double bBlockedPct = bChecks > 0 ? (100.0 * bBlocks / bChecks) : 0.0;

            GATE_LOGGER.info("[RenderYieldGate] blocked {}% of {} checks | queue size last={} max={} (limit={})",
                    String.format(java.util.Locale.ROOT, "%.1f", rBlockedPct), rChecks,
                    renderGateLastQueueSize.get(), renderGateMaxQueueSize.getAndSet(0),
                    renderYieldQueue());

            GATE_LOGGER.info("[BacklogGate] blocked {}% of {} checks | inProgress last={} max={} allowed={}",
                    String.format(java.util.Locale.ROOT, "%.1f", bBlockedPct), bChecks,
                    backlogGateLastInProgress.get(), backlogGateMaxInProgress.getAndSet(0),
                    backlogGateLastAllowed);
        }
    }
}