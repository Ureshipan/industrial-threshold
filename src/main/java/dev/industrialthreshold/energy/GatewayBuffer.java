package dev.industrialthreshold.energy;

/** One endpoint's energy store. Transfers run on the server thread with both endpoints loaded. */
public final class GatewayBuffer {
    public static final long CAPACITY = 20_000_000L;
    public static final int BANDWIDTH = 200_000;
    private long stored;

    public record Transfer(int debited, int credited) {
        public int loss() { return debited - credited; }
    }

    public int receive(int request, boolean simulate) {
        int accepted = Math.min(Math.max(request, 0), PortBudget.feView(CAPACITY - stored));
        if (!simulate) stored += accepted;
        return accepted;
    }

    public int extract(int request, boolean simulate) {
        int extracted = Math.min(Math.max(request, 0), PortBudget.feView(stored));
        if (!simulate) stored -= extracted;
        return extracted;
    }

    public Transfer sendTo(GatewayBuffer receiver, int budget) {
        if (receiver == this) throw new IllegalArgumentException("A gateway cannot feed itself");
        int available = (int) Math.min(stored, Math.clamp(budget, 0, BANDWIDTH));
        int credit = (int) Math.min(available * 9 / 10, CAPACITY - receiver.stored);
        // Keep any remainder which would not deliver another whole FE.
        int debit = Math.ceilDiv(credit * 10, 9);
        stored -= debit;
        receiver.stored += credit;
        return new Transfer(debit, credit);
    }

    public long stored() { return stored; }

    public void restore(long energy) {
        if (energy < 0 || energy > CAPACITY) throw new IllegalArgumentException("Invalid gateway balance");
        stored = energy;
    }
}
