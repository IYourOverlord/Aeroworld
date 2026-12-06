package org.example.aeroworld.command;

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

    private GenOptState() {}
}
