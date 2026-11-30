package dev.industrialthreshold.machine;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.industrialthreshold.machine.ThresholdController.State.*;

class ThresholdControllerTest {
    @Test void loadTrialSpendsRealEnergyAndIgnoresSimulations() {
        var gate = new ThresholdController();
        gate.receive(ThresholdController.CAPACITY,false);
        assertTrue(gate.startTrial());
        assertFalse(gate.startTrial());
        assertFalse(gate.open());
        gate.tick();
        for (int i=0;i<20;i++) {
            gate.receive(20_000,true);
            gate.receive(5_000,false);
            gate.tick();
        }
        assertEquals(5000,gate.measuredInput());
        assertEquals(ThresholdController.CAPACITY-21*20_000+20*5_000,gate.stored());
        assertTrue(gate.open());
        assertFalse(gate.startTrial());
    }

    @Test void openingAndRecoveryChargeExactlyOnce() {
        var gate = new ThresholdController();
        assertFalse(gate.open());
        gate.receive(1,false);
        assertEquals(CHARGING,gate.state());
        gate.receive(ThresholdController.OPEN_COST-1,false);
        assertEquals(READY,gate.state());
        assertTrue(gate.open());
        assertFalse(gate.open());
        assertEquals(0,gate.stored());
        for (int i=0; i<199; i++) gate.tick();
        assertEquals(BROWNOUT,gate.state());
        gate.receive(ThresholdController.HOLD_COST,false);
        gate.tick();
        assertEquals(OPEN,gate.state());
        assertEquals(0,gate.stored());
        assertEquals(0,gate.missedTicks());
    }

    @Test void expiresAtTwoHundredAndCannotReopenForFree() {
        var gate = new ThresholdController();
        gate.receive(ThresholdController.OPEN_COST,false);
        gate.open();
        for (int i=0; i<199; i++) gate.tick();
        var reloaded = new ThresholdController();
        reloaded.restore(gate.stored(),true,gate.missedTicks());
        reloaded.tick();
        assertEquals(OFF,reloaded.state());
        reloaded.tick();
        assertFalse(reloaded.open());
        assertEquals(ThresholdController.CAPACITY,reloaded.receive(Long.MAX_VALUE,true));
        assertEquals(0,reloaded.stored());
    }
}
