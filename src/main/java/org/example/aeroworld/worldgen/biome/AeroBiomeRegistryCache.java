package org.example.aeroworld.worldgen.biome;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class AeroBiomeRegistryCache {

    private static volatile CompletableFuture<Registry<Biome>> REGISTRY_FUTURE = new CompletableFuture<>();

    private static final long WAIT_TIMEOUT_MS = 10_000;

    private AeroBiomeRegistryCache() {}

    private static final java.util.concurrent.ConcurrentHashMap<ResourceLocation, Optional<Holder<Biome>>> HOLDER_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>(64);

    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        REGISTRY_FUTURE.complete(event.getServer().registryAccess().registryOrThrow(Registries.BIOME));
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        REGISTRY_FUTURE = new CompletableFuture<>();
        HOLDER_CACHE.clear();
    }

    public static Optional<Holder<Biome>> get(ResourceLocation id) {
        Optional<Holder<Biome>> cached = HOLDER_CACHE.get(id);
        if (cached != null) return cached;

        Registry<Biome> reg = awaitRegistry();
        if (reg == null) return Optional.empty();

        Optional<Holder<Biome>> holder = reg.getHolder(ResourceKey.create(Registries.BIOME, id)).map(h -> (Holder<Biome>) h);
        if (holder.isPresent()) {
            HOLDER_CACHE.put(id, holder);
        }
        return holder;
    }

    private static Registry<Biome> awaitRegistry() {
        CompletableFuture<Registry<Biome>> future = REGISTRY_FUTURE;
        if (future.isDone()) {
            return future.join();
        }

        String threadName = Thread.currentThread().getName();
        if (threadName.equals("Server thread") || threadName.equals("Render thread") || threadName.equals("main")) {
            return null;
        }

        try {
            return future.join();
        } catch (Exception e) {
            return null;
        }
    }
}