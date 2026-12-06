package org.example.aeroworld.worldgen.dh;

import java.util.concurrent.CompletableFuture;

import org.example.aeroworld.worldgen.dh.AeroHybridStats.Branch;

public final class AeroHybridStatsSelfCheck {

    public static void main(String[] args) {
        assert AeroHybridStats.key(0, 0, 1, 2) != AeroHybridStats.key(0, 1, 1, 2);
        assert AeroHybridStats.key(0, 0, -1, 2) != AeroHybridStats.key(0, 0, 1, 2);
        assert AeroHybridStats.key(0, 0, 1, -2) != AeroHybridStats.key(0, 0, 1, 2);
        assert AeroHybridStats.key(1, 0, 1, 2) != AeroHybridStats.key(0, 0, 1, 2);

        AeroHybridStats.onSection(0, 0, -5, 7, Branch.PHASE1);
        AeroHybridStats.onSection(0, 0, -5, 7, Branch.PHASE2_REAL);
        AeroHybridStats.onSection(0, 0, -5, 7, Branch.PHASE2_REAL);
        AeroHybridStats.onSection(0, 0, 9, 9, Branch.OUTSIDE_FEATURES);
        AeroHybridStats.onSection(0, 0, 9, 9, Branch.OUTSIDE_FEATURES);
        AeroHybridStats.onSection(0, 3, -5, 7, Branch.COARSE);

        assert AeroHybridStats.firstCount(Branch.PHASE1) == 1 && AeroHybridStats.firstCount(Branch.COARSE) == 1;
        assert AeroHybridStats.repeatCount(Branch.PHASE1, Branch.PHASE2_REAL) == 1;
        assert AeroHybridStats.repeatCount(Branch.PHASE2_REAL, Branch.PHASE2_REAL) == 1;
        assert AeroHybridStats.repeatCount(Branch.OUTSIDE_FEATURES, Branch.OUTSIDE_FEATURES) == 1;
        assert AeroHybridStats.repeatCount(Branch.COARSE, Branch.COARSE) == 0;

        AeroHybridStats.onSection(0, 0, -3, 4, Branch.PHASE1);
        AeroHybridStats.onSection(0, 0, 6, -2, Branch.PHASE1);
        AeroHybridStats.onSection(0, 0, 6, -2, Branch.PHASE2_REAL);
        assert AeroHybridStats.phase1Waiting() == 1;
        assert AeroHybridStats.stuckCount(System.currentTimeMillis()) == 0;
        assert AeroHybridStats.stuckCount(System.currentTimeMillis() + 61_000L) == 1;
        assert AeroHybridStats.decodeCoord(AeroHybridStats.key(0, 0, -3, 4) >> 28) == -3 && AeroHybridStats.decodeCoord(AeroHybridStats.key(0, 0, -3, 4)) == 4;
        assert AeroHybridStats.decodeCoord(AeroHybridStats.key(0, 0, 7, -9)) == -9;
        assert AeroHybridStats.dimIndex("a") == AeroHybridStats.dimIndex("a") && AeroHybridStats.dimIndex("a") != AeroHybridStats.dimIndex("b");
        AeroHybridStats.onSection(AeroHybridStats.dimIndex("b"), 0, -3, 4, Branch.PHASE1);
        assert AeroHybridStats.phase1Waiting() == 2;

        AeroHybridStats.onRegenTry();
        AeroHybridStats.onRegenGate(AeroHybridStats.RegenGate.COARSE_WAITING);
        AeroHybridStats.onCanQueue(AeroHybridStats.QueueGate.QUEUE_FULL, 1280, 1280);

        CompletableFuture<Void> f = new CompletableFuture<>();
        assert AeroHybridStats.timeReal(f) == f;
        f.complete(null);

        System.out.println("AeroHybridStatsSelfCheck: all checks passed");
    }
}
