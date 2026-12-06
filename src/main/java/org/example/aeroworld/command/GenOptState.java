package org.example.aeroworld.command;

import java.util.concurrent.atomic.AtomicInteger;

public final class GenOptState {
    public static volatile boolean active;
    public static volatile boolean renderOff;
    public static volatile boolean minDistance;

    private static final AtomicInteger DH_IN_FLIGHT = new AtomicInteger();
    private static volatile long dhLastActivityMs = System.currentTimeMillis();

    private GenOptState() {}

    public static void dhTaskStarted() {
        DH_IN_FLIGHT.incrementAndGet();
        dhLastActivityMs = System.currentTimeMillis();
    }

    public static void dhTaskDone() {
        DH_IN_FLIGHT.decrementAndGet();
        dhLastActivityMs = System.currentTimeMillis();
    }

    public static String autoOffReason(long nowMs, long enabledMs, long timeoutMs, long idleMs) {
        return autoOffReason(nowMs, enabledMs, timeoutMs, idleMs, DH_IN_FLIGHT.get(), dhLastActivityMs);
    }

    static String autoOffReason(long nowMs, long enabledMs, long timeoutMs, long idleMs, int inFlight, long lastActivityMs) {
        if (timeoutMs > 0 && nowMs - enabledMs >= timeoutMs) return "истёк таймер";
        if (inFlight <= 0 && nowMs - Math.max(enabledMs, lastActivityMs) >= idleMs) return "очередь генерации DH пуста";
        return null;
    }
}
