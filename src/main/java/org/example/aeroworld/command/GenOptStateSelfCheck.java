package org.example.aeroworld.command;

public final class GenOptStateSelfCheck {

    public static void main(String[] args) {
        long idle = 30_000, on = 1_000_000;
        assert GenOptState.autoOffReason(on + 29_999, on, 0, idle, 0, 0, true) == null;
        assert GenOptState.autoOffReason(on + 30_000, on, 0, idle, 0, 0, true) != null;
        assert GenOptState.autoOffReason(on + 40_000, on, 0, idle, 0, on + 20_000, true) == null;
        assert GenOptState.autoOffReason(on + 50_000, on, 0, idle, 0, on + 20_000, true) != null;
        assert GenOptState.autoOffReason(on + 600_000, on, 0, idle, 3, on, true) == null;
        assert GenOptState.autoOffReason(on + 60_000, on, 60_000, idle, 3, on + 59_000, true) != null;
        assert GenOptState.autoOffReason(on + 59_999, on, 60_000, idle, 3, on + 59_000, true) == null;
        assert GenOptState.autoOffReason(on + 600_000, on, 0, idle, 0, 0, false) == null;
        System.out.println("GenOptStateSelfCheck OK");
    }
}
