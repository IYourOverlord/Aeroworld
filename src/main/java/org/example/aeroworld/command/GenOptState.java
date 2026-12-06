package org.example.aeroworld.command;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Состояние режима {@code /aeroworld genopt} для клиента. Команда выполняется на серверном потоке, а клиентский
 * миксин и обработчики читают флаги в том же JVM (одиночная игра / интегрированный сервер). На выделенном
 * сервере клиента нет, флаги там остаются false. Класс не импортирует клиентский код, поэтому его безопасно
 * грузить и на сервере.
 */
public final class GenOptState {
    /** true: клиент не рисует мир (см. GameRendererMixin), FPS урезан, поверх HUD выводится подсказка. */
    public static volatile boolean renderOff;
    /** true: клиент временно ставит минимальные дальность прорисовки и симуляции (сервер одиночной игры берёт их из настроек клиента). */
    public static volatile boolean minDistance;

    /** Задачи генерации DH (generateLod мода) в работе и время последней постановки или завершения: по ним genopt видит, что очередь DH пуста. */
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

    /**
     * Пора ли выключать genopt сам: истёк таймер ({@code timeoutMs > 0}) или генерация DH молчит {@code idleMs}
     * (ничего не в работе, новых задач нет; отсчёт не раньше включения режима).
     * ponytail: «очередь пуста» выводится по тишине генератора, а не читается из очереди DH; потолок: очередь, которую
     * DH держит без выдачи задач дольше idleMs (например, шлюзы скорости), будет принята за пустую. Апгрейд: брать
     * getWaitingTaskCount() у WorldGenerationQueue DH.
     *
     * @return причина или null, если продолжать
     */
    public static String autoOffReason(long nowMs, long enabledMs, long timeoutMs, long idleMs) {
        return autoOffReason(nowMs, enabledMs, timeoutMs, idleMs, DH_IN_FLIGHT.get(), dhLastActivityMs);
    }

    static String autoOffReason(long nowMs, long enabledMs, long timeoutMs, long idleMs, int inFlight, long lastActivityMs) {
        if (timeoutMs > 0 && nowMs - enabledMs >= timeoutMs) return "истёк таймер";
        if (inFlight <= 0 && nowMs - Math.max(enabledMs, lastActivityMs) >= idleMs) return "очередь генерации DH пуста";
        return null;
    }
}
