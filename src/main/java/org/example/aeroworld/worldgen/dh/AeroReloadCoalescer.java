package org.example.aeroworld.worldgen.dh;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongConsumer;

public final class AeroReloadCoalescer {

    public static final long QUIET_MS = Math.max(0, Long.getLong("aeroworld.dhReloadQuietMs", 2500L));
    public static final long HOLD_MS = Math.max(QUIET_MS, Long.getLong("aeroworld.dhReloadHoldMs", 8000L));
    public static final int EXEMPT_BELOW_DETAIL = Integer.getInteger("aeroworld.dhReloadExemptBelowDetail", 7);
    public static final boolean ENABLED = QUIET_MS > 0;

    private static final AtomicLong HELD = new AtomicLong();
    private static final AtomicLong ABSORBED = new AtomicLong();
    private static final AtomicLong RELEASED = new AtomicLong();
    private static final AtomicLong FORCED = new AtomicLong();
    private static final AtomicLong BYPASSED = new AtomicLong();

    private final long quietNs;
    private final long holdNs;
    private final ConcurrentHashMap<Long, long[]> pending = new ConcurrentHashMap<>();

    public AeroReloadCoalescer(long quietMs, long holdMs) {
        this.quietNs = quietMs * 1_000_000L;
        this.holdNs = holdMs * 1_000_000L;
    }

    public void trigger(long pos, long nowNs) {
        HELD.incrementAndGet();
        pending.compute(pos, (k, v) -> {
            if (v == null) return new long[]{nowNs, nowNs};
            ABSORBED.incrementAndGet();
            v[1] = nowNs;
            return v;
        });
    }

    public static void noteBypass() { BYPASSED.incrementAndGet(); }

    public void releaseReady(long nowNs, LongConsumer sink) {
        if (pending.isEmpty()) return;
        for (Long key : pending.keySet()) {
            pending.computeIfPresent(key, (k, v) -> {
                boolean forced = nowNs - v[0] >= holdNs;
                if (!forced && nowNs - v[1] < quietNs) return v;
                RELEASED.incrementAndGet();
                if (forced && nowNs - v[1] < quietNs) FORCED.incrementAndGet();
                sink.accept(k);
                return null;
            });
        }
    }

    public int pendingCount() { return pending.size(); }

    public static String drainStats(double elapsedSec) {
        long held = HELD.getAndSet(0), abs = ABSORBED.getAndSet(0), rel = RELEASED.getAndSet(0),
                forced = FORCED.getAndSet(0), byp = BYPASSED.getAndSet(0);
        if (held == 0 && rel == 0 && byp == 0) return null;
        return String.format(Locale.ROOT,
                "quiet=%dms hold=%dms exempt<d%d | held %d (%.1f/s) absorbed %d (%.0f%%) released %d (%.1f/s) forced-by-hold %d bypassed %d",
                QUIET_MS, HOLD_MS, EXEMPT_BELOW_DETAIL, held, held / Math.max(elapsedSec, 1e-9), abs,
                held == 0 ? 0.0 : 100.0 * abs / held, rel, rel / Math.max(elapsedSec, 1e-9), forced, byp);
    }
}
