package org.example.aeroworld.worldgen.dh;

import net.minecraft.world.level.LevelHeightAccessor;

/**
 * Лёгкие чанки-заглушки вокруг батча реального chunk-gen DH (эксперимент, {@code -Daeroworld.dhLeanRing=true}).
 * <p>
 * {@code DhChunkGenerator.generateChunks} создаёт ProtoChunk для всего квадрата батча + 8 чанков вокруг (4x4 -> 20x20 = 400),
 * из них 384 только затем, чтобы {@code createReferences} мог прочитать пустые {@code getAllStarts()} (при границе региона 0
 * они никогда не генерируются). В мире высотой 2096 каждый такой ProtoChunk это 131 секция с двумя PalettedContainer,
 * то есть ~50 тыс. секций мусора на батч. Заглушка с одной секцией и тем же {@code minBuildHeight} даёт те же пустые
 * структуры, биом PLAINS и высоту пустой колонки; блоки вне её диапазона читаются как VOID_AIR (тоже воздух), а запись
 * в чанки за регионом отклоняет сам {@code DhLitWorldGenRegion.ensureCanWrite}.
 * <p>
 * Только при {@code dhBorder = 0} (по умолчанию; границу задаёт BatchGenerationEnvironmentNeoforgeMixin); с границей > 0 такие
 * чанки попали бы в регион генерации. Переключение на заглушку делает {@code LeanRingMixin}: флаг ставится вокруг единственного
 * вызова создания чанка кольца, поэтому чанки самого батча остаются полноразмерными.
 * <p>
 * Тот же миксин пробами замеряет стадии DH (ring, light, hmap, direct, batch) в {@link AeroGenStageStats} при
 * {@code dhPoolStats=true}, в том числе без флага заглушки: это базовая цена для A/B. Пробы {@link #begin}/{@link #end}
 * хранят метку времени по стадии в потоке (вложенность разных стадий допустима, одной стадии нет).
 */
public final class AeroLeanRing {

    public static final boolean ENABLED = Boolean.getBoolean("aeroworld.dhLeanRing");

    /** [стадия] = метка времени начала для {@link AeroGenStageStats}; [STAGES] = 1, пока поток создаёт чанк кольца. */
    private static final ThreadLocal<long[]> STATE = ThreadLocal.withInitial(() -> new long[AeroGenStageStats.STAGES + 1]);

    private AeroLeanRing() { }

    public static void begin(int stage) {
        long[] s = STATE.get();
        s[stage] = AeroGenStageStats.start();
        if (stage == AeroGenStageStats.RING) s[AeroGenStageStats.STAGES] = 1;
    }

    public static void end(int stage) {
        long[] s = STATE.get();
        if (stage == AeroGenStageStats.RING) s[AeroGenStageStats.STAGES] = 0;
        AeroGenStageStats.end(stage, s[stage]);
    }

    /** Сбрасывает флаг кольца без записи времени (начало батча: прошлый мог оборваться между begin и end). */
    public static void reset() {
        STATE.get()[AeroGenStageStats.STAGES] = 0;
    }

    /** Высота для {@code new ProtoChunk(...)}: заглушка внутри чанка кольца при включённом флаге, иначе без изменений. */
    public static LevelHeightAccessor height(LevelHeightAccessor level) {
        return ENABLED && STATE.get()[AeroGenStageStats.STAGES] == 1 ? new Height(level.getMinBuildHeight()) : level;
    }

    /** Одна секция (16 блоков) от {@code minBuildHeight} мира. */
    private record Height(int minY) implements LevelHeightAccessor {
        @Override public int getHeight() { return 16; }
        @Override public int getMinBuildHeight() { return minY; }
    }
}
