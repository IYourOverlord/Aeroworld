package org.example.aeroworld.command;

/**
 * Self-check для {@link GenOptState#autoOffReason}: таймер, тишина генератора, задачи в работе, отсчёт не раньше включения.
 * Запуск: {@code javac -d /tmp/go GenOptState.java GenOptStateSelfCheck.java && java -ea -cp /tmp/go org.example.aeroworld.command.GenOptStateSelfCheck}
 */
public final class GenOptStateSelfCheck {

    public static void main(String[] args) {
        long idle = 30_000, on = 1_000_000;
        // активность была давно, но режим включён только что: ждём idle от включения
        assert GenOptState.autoOffReason(on + 29_999, on, 0, idle, 0, 0) == null;
        assert GenOptState.autoOffReason(on + 30_000, on, 0, idle, 0, 0) != null;
        // задача завершилась недавно: отсчёт от неё
        assert GenOptState.autoOffReason(on + 40_000, on, 0, idle, 0, on + 20_000) == null;
        assert GenOptState.autoOffReason(on + 50_000, on, 0, idle, 0, on + 20_000) != null;
        // задачи в работе: не пусто, сколько бы ни прошло
        assert GenOptState.autoOffReason(on + 600_000, on, 0, idle, 3, on) == null;
        // таймер срабатывает даже при работе генератора; 0 = без таймера
        assert GenOptState.autoOffReason(on + 60_000, on, 60_000, idle, 3, on + 59_000) != null;
        assert GenOptState.autoOffReason(on + 59_999, on, 60_000, idle, 3, on + 59_000) == null;
        System.out.println("GenOptStateSelfCheck OK");
    }
}
