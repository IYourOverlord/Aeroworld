package org.example.aeroworld.worldgen.dh;

/**
 * Self-check для {@link AeroGenStageStats}: подсчёт, потоки, доля, обнуление окна, поведение при выключенном флаге.
 * Запуск: {@code javac -d /tmp/gs AeroGenStageStats.java AeroGenStageStatsSelfCheck.java && java -ea -cp /tmp/gs org.example.aeroworld.worldgen.dh.AeroGenStageStatsSelfCheck}
 */
public final class AeroGenStageStatsSelfCheck {

    public static void main(String[] args) {
        long now = 1_000_000L;
        assert AeroGenStageStats.drain(10.0, now += 30_000L) == null : "пустое окно";

        // noise: два вызова (30 и 10 мс, всего 40 мс); surface: один вызов 60 мс, поэтому доли 40% и 60%
        AeroGenStageStats.record(AeroGenStageStats.NOISE, 30_000_000L);
        AeroGenStageStats.record(AeroGenStageStats.NOISE, 10_000_000L);
        AeroGenStageStats.record(AeroGenStageStats.SURFACE, 60_000_000L);
        String out = AeroGenStageStats.drain(10.0, now += 30_000L);
        assert out != null : "null";
        assert out.contains("noise n=2 (0.2/s) threads=0.00 avg 20.00 ms share 40%") : out;
        assert out.contains("| surface n=1 (0.1/s) threads=0.01 avg 60.00 ms share 60%") : out;
        assert !out.contains("ring") : "стадия без вызовов не выводится: " + out;
        assert AeroGenStageStats.drain(10.0, now += 30_000L) == null : "окно не обнулено";

        // 1 поток занят всё окно: 10 с работы за 10 с
        AeroGenStageStats.record(AeroGenStageStats.VANILLA, 10_000_000_000L);
        assert AeroGenStageStats.drain(10.0, now += 30_000L).contains("vanilla n=1 (0.1/s) threads=1.00 avg 10000.00 ms share 100%");

        // стадии-обёртки (batch, direct) выводятся, но не входят в share стадий-листьев
        AeroGenStageStats.record(AeroGenStageStats.NOISE, 30_000_000L);
        AeroGenStageStats.record(AeroGenStageStats.RING, 10_000_000L);
        AeroGenStageStats.record(AeroGenStageStats.BATCH, 100_000_000L);
        AeroGenStageStats.record(AeroGenStageStats.DIRECT, 60_000_000L);
        out = AeroGenStageStats.drain(10.0, now += 30_000L);
        assert out.contains("noise n=1 (0.1/s) threads=0.00 avg 30.00 ms share 75%") : out;
        assert out.contains("ring n=1 (0.1/s) threads=0.00 avg 10.00 ms share 25%") : out;
        assert out.contains("direct n=1 (0.1/s) threads=0.01 avg 60.00 ms wraps") : out;
        assert out.contains("batch n=1 (0.1/s) threads=0.01 avg 100.00 ms wraps") : out;

        // второй отчёт через 1,5 с (простаивающее измерение) не забирает данные и не печатает строку
        AeroGenStageStats.record(AeroGenStageStats.NOISE, 5_000_000L);
        assert AeroGenStageStats.drain(10.0, now += 30_000L) != null : "первый отчёт окна";
        AeroGenStageStats.record(AeroGenStageStats.NOISE, 7_000_000L);
        assert AeroGenStageStats.drain(10.0, now + 1_500L) == null : "повторный отчёт <5 с обязан вернуть null";
        assert AeroGenStageStats.drain(10.0, now += 30_000L).contains("noise n=1") : "данные потеряны повторным отчётом";

        // флаг выключен (по умолчанию): метка 0, lap и end ничего не пишут
        if (!AeroGenStageStats.ENABLED) {
            assert AeroGenStageStats.start() == 0L;
            assert AeroGenStageStats.lap(AeroGenStageStats.TAIL, 0L) == 0L;
            AeroGenStageStats.end(AeroGenStageStats.RING, 0L);
            assert AeroGenStageStats.drain(1.0, now += 30_000L) == null : "выключенный замер записал стадию";
        }
        System.out.println("AeroGenStageStatsSelfCheck OK");
    }
}
