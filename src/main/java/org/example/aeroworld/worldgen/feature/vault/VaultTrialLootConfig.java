package org.example.aeroworld.worldgen.feature.vault;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record VaultTrialLootConfig(
        ResourceLocation vaultLootNormal,
        ResourceLocation vaultLootOminous,
        ResourceLocation trialLootNormal,
        ResourceLocation trialLootOminous,
        List<SpawnPotential> spawnPotentials
) {

    public record SpawnPotential(ResourceLocation entityId, int weight) {
    }

    public static final VaultTrialLootConfig LAYER_2 = new VaultTrialLootConfig(
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer2/vault_normal"),
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer2/vault_ominous"),
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer2/trial_spawner_normal"),
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer2/trial_spawner_ominous"),
            List.of(
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("zombie"), 2),
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("skeleton"), 2),
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("spider"), 1),
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("husk"), 1)
            )
    );

    public static final VaultTrialLootConfig LAYER_3 = new VaultTrialLootConfig(
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer3/vault_normal"),
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer3/vault_ominous"),
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer3/trial_spawner_normal"),
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer3/trial_spawner_ominous"),
            List.of(
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("zombie"), 2),
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("skeleton"), 2),
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("spider"), 1),
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("husk"), 1)
            )
    );

    public static final VaultTrialLootConfig LAYER_4 = new VaultTrialLootConfig(
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer4/vault_normal"),
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer4/vault_ominous"),
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer4/trial_spawner_normal"),
            ResourceLocation.fromNamespaceAndPath("aeroworld", "gameplay/layer4/trial_spawner_ominous"),
            List.of(
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("zombie"), 2),
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("skeleton"), 2),
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("spider"), 1),
                    new SpawnPotential(ResourceLocation.withDefaultNamespace("husk"), 1)
            )
    );
}
