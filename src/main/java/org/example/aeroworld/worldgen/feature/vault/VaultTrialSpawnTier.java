package org.example.aeroworld.worldgen.feature.vault;

public enum VaultTrialSpawnTier {

    POOR(1, 1),

    MEDIUM(2, 3),

    RICH(3, 5);

    private final int vaultCount;
    private final int trialSpawnerCount;

    VaultTrialSpawnTier(int vaultCount, int trialSpawnerCount) {
        this.vaultCount = vaultCount;
        this.trialSpawnerCount = trialSpawnerCount;
    }

    public int vaultCount() {
        return vaultCount;
    }

    public int trialSpawnerCount() {
        return trialSpawnerCount;
    }
}
