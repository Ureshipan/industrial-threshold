package dev.industrialthreshold.energy;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PortBudgetTest {
    @Test void uEne01_02_03_07_sharedTickAndSimulation() {
        var budget = new PortBudget();
        assertEquals(0, budget.transfer(0, -10, 50, false));
        for (int i = 0; i < 100; i++) {
            assertEquals(50, budget.transfer(0, Integer.MAX_VALUE, 50, true));
        }
        int total = 0;
        for (int i = 0; i < 100; i++) total += budget.transfer(0, 3, 50, false);
        assertEquals(50, total);
        assertEquals(50, budget.transfer(1, Integer.MAX_VALUE, 50, false));
        assertEquals(0, budget.transfer(1, 1, 50, true));
    }

    @Test void uEne05_06_randomRequestsAndSaturation() {
        long seed = 0x175EED;
        var random = new Random(seed);
        var budget = new PortBudget();
        long committed = 0;
        for (int tick = 0; tick < 10000; tick++) {
            int remaining = Integer.MAX_VALUE;
            for (int call = 0; call < 10; call++) {
                int request = random.nextInt();
                boolean simulate = random.nextBoolean();
                int accepted = budget.transfer(tick, request, Integer.MAX_VALUE, simulate);
                assertEquals(Math.clamp(request, 0, remaining), accepted, "seed=" + seed);
                if (!simulate) {
                    remaining -= accepted;
                    committed += accepted;
                }
            }
        }
        assertTrue(committed > Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, PortBudget.feView(committed));
    }
}
