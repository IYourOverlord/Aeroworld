package org.example.aeroworld.mixin.dh;

import net.minecraft.world.level.LevelHeightAccessor;
import org.example.aeroworld.worldgen.dh.AeroGenStageStats;
import org.example.aeroworld.worldgen.dh.AeroLeanRing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Лёгкие чанки-заглушки кольца батча DH ({@link AeroLeanRing}) и пробы стадий DH для {@link AeroGenStageStats}.
 * Применяется плагином только при {@code -Daeroworld.dhLeanRing=true} или {@code -Daeroworld.dhPoolStats=true}.
 * <p>
 * ВАЖНО (DH 3.4.0 проверено по джару): в NeoForge-сборке работают классы с суффиксом {@code _neoforge}
 * (DependencySetup_neoforge -> WrapperFactory_neoforge -> DhChunkGenerator_neoforge); классы без суффикса относятся к Fabric
 * и на NeoForge не используются. Исходники DH без суффикса для имён целей не годятся.
 * Ниже старое описание: в игре работает класс {@code DhChunkGenerator_neoforge}: на него уже стоит
 * BatchGenerationEnvironmentNeoforgeMixin, а базовый {@code DhChunkGenerator} из исходников не загружается (первая версия
 * этого миксина целилась в него и не применилась). Поэтому цели заданы строками с суффиксом, неизвестное имя
 * {@code ChunkFileReader} продублировано базовым: отсутствующая цель даёт только предупреждение Mixin. Все инжекты
 * {@code require = 0}, цели вызовов без владельца (имена вызываемых методов DH: CreateProtoChunkWrapper, createDhHeightMaps),
 * поэтому несовпадение имён не роняет игру, а строка {@code GenStages:} без нужной стадии показывает, что проба не сработала.
 * <p>
 * Точки: {@code generateChunks} (HEAD/RETURN = batch; вокруг CreateProtoChunkWrapper = ring, чанки кольца; вокруг
 * generateDirect = direct), внутри {@code generateDirect} вокруг bakeChunkBlockLighting = light; createDhHeightMaps в обоих
 * методах = hmap; в {@code LodDataBuilder#createFromChunk} (HEAD/RETURN) = lodbuild; в {@code ChunkFileReader#CreateProtoChunk}
 * подменяется высота при создании чанка кольца.
 */
@Mixin(targets = {
        "com.seibel.distanthorizons.common.wrappers.worldGeneration.DhChunkGenerator_neoforge",
        "com.seibel.distanthorizons.common.wrappers.worldGeneration.chunkFileHandling.ChunkFileReader_neoforge",
        "com.seibel.distanthorizons.common.wrappers.worldGeneration.chunkFileHandling.ChunkFileReader",
        "com.seibel.distanthorizons.core.dataObjects.transformers.LodDataBuilder"
}, remap = false)
public class LeanRingMixin {

    private static final String CREATE_WRAPPER = "CreateProtoChunkWrapper";
    private static final String GENERATE_DIRECT =
            "Lcom/seibel/distanthorizons/common/wrappers/worldGeneration/DhChunkGenerator_neoforge;generateDirect";
    private static final String BAKE_LIGHT = "Lcom/seibel/distanthorizons/core/generation/DhLightingEngine;bakeChunkBlockLighting";
    private static final String HEIGHT_MAPS = "createDhHeightMaps";

    // batch: весь generateChunks; HEAD заодно сбрасывает флаг кольца, если прошлый батч оборвался исключением
    @Inject(method = "generateChunks", at = @At("HEAD"), require = 0)
    private void aeroworld$batchBegin(CallbackInfo ci) {
        AeroLeanRing.reset();
        AeroLeanRing.begin(AeroGenStageStats.BATCH);
    }

    @Inject(method = "generateChunks", at = @At("RETURN"), require = 0)
    private void aeroworld$batchEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.BATCH);
    }

    // ring: единственный вызов создания «пустого» чанка кольца в generateChunks
    @Inject(method = "generateChunks", at = @At(value = "INVOKE", target = CREATE_WRAPPER), require = 0)
    private void aeroworld$ringBegin(CallbackInfo ci) {
        AeroLeanRing.begin(AeroGenStageStats.RING);
    }

    @Inject(method = "generateChunks", at = @At(value = "INVOKE", target = CREATE_WRAPPER, shift = At.Shift.AFTER), require = 0)
    private void aeroworld$ringEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.RING);
    }

    // direct: каждый из четырёх вызовов generateDirect (шаги генерации + свет и карты высот в finally)
    @Inject(method = "generateChunks", at = @At(value = "INVOKE", target = GENERATE_DIRECT), require = 0)
    private void aeroworld$directBegin(CallbackInfo ci) {
        AeroLeanRing.begin(AeroGenStageStats.DIRECT);
    }

    @Inject(method = "generateChunks", at = @At(value = "INVOKE", target = GENERATE_DIRECT, shift = At.Shift.AFTER), require = 0)
    private void aeroworld$directEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.DIRECT);
    }

    // light: блочный свет на каждый чанк окна
    @Inject(method = "generateDirect", at = @At(value = "INVOKE", target = BAKE_LIGHT), require = 0)
    private void aeroworld$lightBegin(CallbackInfo ci) {
        AeroLeanRing.begin(AeroGenStageStats.LIGHT);
    }

    @Inject(method = "generateDirect", at = @At(value = "INVOKE", target = BAKE_LIGHT, shift = At.Shift.AFTER), require = 0)
    private void aeroworld$lightEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.LIGHT);
    }

    // hmap: высотные карты DH (в generateDirect на каждый чанк окна, в generateChunks для уже существующих)
    @Inject(method = {"generateDirect", "generateChunks"}, at = @At(value = "INVOKE", target = HEIGHT_MAPS), require = 0)
    private void aeroworld$hmapBegin(CallbackInfo ci) {
        AeroLeanRing.begin(AeroGenStageStats.HMAP);
    }

    @Inject(method = {"generateDirect", "generateChunks"}, at = @At(value = "INVOKE", target = HEIGHT_MAPS, shift = At.Shift.AFTER), require = 0)
    private void aeroworld$hmapEnd(CallbackInfo ci) {
        AeroLeanRing.end(AeroGenStageStats.HMAP);
    }

    // lodbuild: упаковка чанка в данные LOD (DhWorldGenerator после batch, на том же потоке; остальные вызовы DH тоже попадут)
    @Inject(method = "createFromChunk", at = @At("HEAD"), require = 0)
    private static void aeroworld$lodBuildBegin(CallbackInfoReturnable<?> cir) {
        AeroLeanRing.begin(AeroGenStageStats.LODBUILD);
    }

    @Inject(method = "createFromChunk", at = @At("RETURN"), require = 0)
    private static void aeroworld$lodBuildEnd(CallbackInfoReturnable<?> cir) {
        AeroLeanRing.end(AeroGenStageStats.LODBUILD);
    }

    // высота чанка кольца: третий аргумент конструктора ProtoChunk в CreateProtoChunk
    @ModifyArg(method = "CreateProtoChunk",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ProtoChunk;<init>"),
            index = 2, require = 0)
    private static LevelHeightAccessor aeroworld$leanRingHeight(LevelHeightAccessor level) {
        return AeroLeanRing.height(level);
    }
}
