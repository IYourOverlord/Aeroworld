package org.example.aeroworld.command;

import java.util.concurrent.atomic.AtomicInteger;

public final class GenOptState {
    public static final boolean PAUSE_PROPAGATION = Boolean.getBoolean("aeroworld.dhPausePropagation");

    public static volatile boolean active;
    public static volatile boolean renderOff;
    public static volatile boolean minDistance;

    private static final AtomicInteger DH_IN_FLIGHT = new AtomicInteger();
    private static volatile long dhLastActivityMs = System.currentTimeMillis();
    private static volatile boolean dhTaskSeen;

    private GenOptState() {}

    public static void resetTaskSeen() { dhTaskSeen = DH_IN_FLIGHT.get() > 0; }

    public static void dhTaskStarted() {
        dhTaskSeen = true;
        DH_IN_FLIGHT.incrementAndGet();
        dhLastActivityMs = System.currentTimeMillis();
    }

    public static void dhTaskDone() {
        DH_IN_FLIGHT.decrementAndGet();
        dhLastActivityMs = System.currentTimeMillis();
    }

    public static String autoOffReason(long nowMs, long enabledMs, long timeoutMs, long idleMs) {
        return autoOffReason(nowMs, enabledMs, timeoutMs, idleMs, DH_IN_FLIGHT.get(), dhLastActivityMs, dhTaskSeen);
    }

    static String autoOffReason(long nowMs, long enabledMs, long timeoutMs, long idleMs, int inFlight, long lastActivityMs, boolean taskSeen) {
        if (timeoutMs > 0 && nowMs - enabledMs >= timeoutMs) return "commands.aeroworld.genopt.reason_timeout";
        if (taskSeen && inFlight <= 0 && nowMs - Math.max(enabledMs, lastActivityMs) >= idleMs) return "commands.aeroworld.genopt.reason_idle";
        return null;
    }
}
