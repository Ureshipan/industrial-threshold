package dev.industrialthreshold.energy;

import org.junit.jupiter.api.Test;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class GatewayBufferTest {
    @Test void limitsDebitWhenReceiverHasOneUnitFree() {
        var sender = new GatewayBuffer();
        var receiver = new GatewayBuffer();
        sender.restore(GatewayBuffer.CAPACITY);
        receiver.restore(GatewayBuffer.CAPACITY - 1);
        var transfer = sender.sendTo(receiver, Integer.MAX_VALUE);
        assertEquals(new GatewayBuffer.Transfer(2, 1), transfer);
        assertEquals(GatewayBuffer.CAPACITY, receiver.stored());
        assertEquals(new GatewayBuffer.Transfer(0, 0), sender.sendTo(receiver, Integer.MAX_VALUE));
        assertEquals(GatewayBuffer.CAPACITY - 2, sender.stored());
    }

    @Test void randomizedDepositsTransfersAndWithdrawalsConserveEnergy() {
        var sender = new GatewayBuffer();
        var receiver = new GatewayBuffer();
        var random = new Random(418_523);
        long balance = 0;
        for (int i = 0; i < 100_000; i++) {
            int deposit = random.nextInt(-100, 400_001);
            int quote = sender.receive(deposit, true);
            assertEquals(quote, sender.receive(deposit, false));
            balance += quote;
            int budget = random.nextInt(-100, 300_001);
            var transfer = sender.sendTo(receiver, budget);
            assertTrue(transfer.debited() <= Math.clamp(budget, 0, GatewayBuffer.BANDWIDTH));
            assertEquals(transfer.debited() * 9 / 10, transfer.credited());
            balance -= transfer.loss();
            balance -= receiver.extract(random.nextInt(-100, 200_001), false);
            assertEquals(balance, sender.stored() + receiver.stored());
            assertTrue(sender.stored() >= 0 && sender.stored() <= GatewayBuffer.CAPACITY);
            assertTrue(receiver.stored() >= 0 && receiver.stored() <= GatewayBuffer.CAPACITY);
        }
    }
}
