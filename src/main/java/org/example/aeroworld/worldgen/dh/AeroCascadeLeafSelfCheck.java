package org.example.aeroworld.worldgen.dh;

public final class AeroCascadeLeafSelfCheck {

    public static void main(String[] args) {
        assert !AeroCascadeLeaf.shouldSkip(0, 7, 0, 0, 128, 0, 0) : "радиус 0 = выключено";
        assert !AeroCascadeLeaf.shouldSkip(1024, 7, 0, 0, 128, 0, 0) : "под игроком не пропускать";
        assert !AeroCascadeLeaf.shouldSkip(1024, 7, 1024, 0, 128, 0, 0) : "край на радиусе";
        assert AeroCascadeLeaf.shouldSkip(1024, 7, 1025, 0, 128, 0, 0) : "край за радиусом";
        assert AeroCascadeLeaf.shouldSkip(1024, 7, 0, 1025, 128, 0, 0);
        assert AeroCascadeLeaf.shouldSkip(1024, 7, -1025 - 128, 0, 128, 0, 0);
        assert !AeroCascadeLeaf.shouldSkip(1024, 7, -1024 - 128, 0, 128, 0, 0);
        assert !AeroCascadeLeaf.shouldSkip(1024, 8, 100_000, 0, 256, 0, 0);
        assert !AeroCascadeLeaf.shouldSkip(1024, 6, 100_000, 0, 64, 0, 0);
        assert !AeroCascadeLeaf.shouldSkip(1024, 7, 5000, 5000, 128, 5000, 5000);
        assert AeroCascadeLeaf.shouldSkip(1024, 7, 5000 + 1025, 5000, 128, 5000, 5000);
        if (AeroCascadeLeaf.RADIUS == 0) {
            AeroCascadeLeaf.remember(42L);
            assert !AeroCascadeLeaf.rearmDue(0, 0) : "радиус 0: возврат выключен";
        } else {
            assert !AeroCascadeLeaf.rearmDue(0, 0) : "пустой список: не пора";
            AeroCascadeLeaf.remember(42L);
            assert AeroCascadeLeaf.rearmDue(0, 0) : "первый раз пора";
            assert AeroCascadeLeaf.rearmDue(0, 0) : "ожидание держится, пока просмотр не закончен";
            AeroCascadeLeaf.rearmDone(128, 128);
            assert AeroCascadeLeaf.rearmDue(0, 0) : "лимит достигнут: продолжать";
            AeroCascadeLeaf.rearmDone(3, 128);
            assert !AeroCascadeLeaf.rearmDue(100, 0) : "сдвиг меньше RADIUS/4: не пора";
            assert AeroCascadeLeaf.rearmDue(256, 0) : "сдвиг на RADIUS/4: пора";
            var it = AeroCascadeLeaf.skippedIterator();
            assert it.hasNext() && it.next() == 42L;
            it.remove();
            assert AeroCascadeLeaf.drainRearmed() == 131 : "счётчик возвращённых";
        }
        System.out.println("AeroCascadeLeafSelfCheck OK");
    }
}
