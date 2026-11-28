package dev.industrialthreshold.reality;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StabilitySolverTest {
    @Test void emptyNetworkPreservesBaseline() {
        assertEquals(.23, StabilitySolver.target(.23), 1e-12);
    }

    @Test void fieldDependsOnPaidEnergyAndDistance() {
        assertEquals(3125, StabilitySolver.requiredPower(16));
        assertEquals(3528, StabilitySolver.requiredPower(17));
        assertEquals(50000, StabilitySolver.requiredPower(64));
        assertEquals(0, StabilitySolver.contribution(8, 16, 0));
        assertEquals(.25, StabilitySolver.contribution(8, 16, .5));
        assertEquals(.5, StabilitySolver.contribution(8, 16, 1));
        assertEquals(0, StabilitySolver.contribution(16, 16, 1));
        assertEquals(0, StabilitySolver.contribution(17, 16, 1));
    }

    @Test void overlappingFieldsCombineMultiplicatively() {
        assertEquals(.82, StabilitySolver.target(.2, .25, .7), 1e-12);
        assertEquals(StabilitySolver.target(.2, .7, .25), StabilitySolver.target(.2, .25, .7), 1e-12);
        assertEquals(1, StabilitySolver.target(.2, 1, .7));
    }

    @Test void powerTransitionsHaveAsymmetricRatesAndHysteresis() {
        assertEquals(.85, StabilitySolver.step(.77, 1), 1e-12);
        assertEquals(.73, StabilitySolver.step(.77, 0), 1e-12);
        assertEquals(.79, StabilitySolver.step(.77, .79));
        assertTrue(StabilitySolver.safe(false, .8));
        assertFalse(StabilitySolver.safe(false, .79));
        assertTrue(StabilitySolver.safe(true, .66));
        assertFalse(StabilitySolver.safe(true, .65));
    }
}
