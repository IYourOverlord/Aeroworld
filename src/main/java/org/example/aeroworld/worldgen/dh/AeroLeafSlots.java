package org.example.aeroworld.worldgen.dh;

import java.util.concurrent.atomic.AtomicInteger;

final class AeroLeafSlots {

    private final AtomicInteger inFlight = new AtomicInteger();

    boolean tryAcquire(int cap) {
        int n;
        do {
            n = inFlight.get();
            if (cap > 0 && n >= cap) return false;
        } while (!inFlight.compareAndSet(n, n + 1));
        return true;
    }

    void release() {
        inFlight.decrementAndGet();
    }

    int get() {
        return inFlight.get();
    }
}
