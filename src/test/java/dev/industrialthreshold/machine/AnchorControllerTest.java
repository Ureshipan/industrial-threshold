package dev.industrialthreshold.machine;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnchorControllerTest {
    @Test void partialPowerIsDebitedBeforeItContributes() {
        var anchor = new AnchorController();
        anchor.restore(75_000, 64);
        assertEquals(0, anchor.paidFraction());
        anchor.tick();
        assertEquals(1, anchor.paidFraction());
        assertEquals(25_000, anchor.stored());
        anchor.tick();
        assertEquals(.5, anchor.paidFraction());
        assertEquals(0, anchor.stored());
        anchor.tick();
        assertEquals(0, anchor.paidFraction());
    }

    @Test void reloadRestoresBufferWithoutReplayingFieldPayment() {
        var anchor = new AnchorController();
        assertEquals(AnchorController.CAPACITY, anchor.receive(Integer.MAX_VALUE, true));
        assertEquals(0, anchor.stored());
        anchor.receive(Integer.MAX_VALUE, false);
        anchor.tick();
        long balance = anchor.stored();
        anchor.restore(balance, 16);
        assertEquals(0, anchor.paid());
        assertEquals(balance, anchor.stored());
        assertEquals(3125, anchor.receive(Integer.MAX_VALUE, false));
    }
}
