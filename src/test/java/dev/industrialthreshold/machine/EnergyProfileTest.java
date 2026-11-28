package dev.industrialthreshold.machine;

import dev.industrialthreshold.reality.StabilitySolver;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EnergyProfileTest {
    @Test void invalidPriceFactorsAreRejected() {
        for (double factor : new double[] {0, -1, Double.NaN, Double.POSITIVE_INFINITY, 2.01}) {
            assertThrows(IllegalArgumentException.class, () -> StabilitySolver.requiredPower(16, factor));
        }
    }

    @Test void largestStandardOpeningFitsExistingBuffer() {
        var portal = new ThresholdController(() -> 2);
        portal.receive(ThresholdController.CAPACITY - 1, false);
        assertFalse(portal.open());
        portal.receive(1, false);
        assertTrue(portal.open());
        assertEquals(0, portal.stored());
    }

    @Test void smallPositiveCostsRoundUpAndAnchorRoundsOnlyOnce() {
        var portal = new ThresholdController(() -> Double.MIN_NORMAL / 4);
        assertEquals(1, portal.openingCost());
        assertEquals(1, portal.holdingCost());
        assertEquals(1, StabilitySolver.requiredPower(16, Double.MIN_NORMAL / 4));
        // At radius 18 the base price is 3955.078125. Rounding before scaling would charge 7912.
        assertEquals(7911, StabilitySolver.requiredPower(18, 2));
        var anchor = new AnchorController(() -> .375);
        anchor.restore(1171, 16);
        anchor.tick();
        assertEquals(1172, anchor.requiredPower());
        assertEquals(1171.0 / 1172, anchor.paidFraction());
    }
}
