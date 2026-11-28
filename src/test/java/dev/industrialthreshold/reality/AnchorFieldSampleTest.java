package dev.industrialthreshold.reality;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnchorFieldSampleTest {
    @Test void samplingTickPulsePaysForOnlyOneTick() {
        var sample = new AnchorFieldSample();
        for (int tick = 1; tick <= 20; tick++) sample.record(tick, 64, 50_000, tick == 20 ? 50_000 : 0);
        assertEquals(.05, sample.paidFraction(), 1e-12);
        for (int tick = 21; tick <= 40; tick++) sample.record(tick, 64, 50_000, 25_000);
        assertEquals(.5, sample.paidFraction(), 1e-12);
        for (int tick = 41; tick <= 60; tick++) sample.record(tick, 64, 50_000, 50_000);
        assertEquals(1, sample.paidFraction());
    }

    @Test void reconfigurationAndReloadCannotSpendOldRadiusPayments() {
        var sample = new AnchorFieldSample();
        for (int tick = 1; tick < 20; tick++) sample.record(tick, 16, 3125, 3125);
        sample.record(20, 64, 50_000, 0);
        assertEquals(0, sample.paidFraction());
        sample.record(21, 64, 50_000, 50_000);
        sample.clear();
        sample.record(40, 64, 50_000, 0);
        assertEquals(0, sample.paidFraction());
    }
}
