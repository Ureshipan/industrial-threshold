package dev.industrialthreshold.machine;

/** Energy accounting for one server-ticking Threshold I. */
public final class ThresholdController {
    public enum State { OFF, CHARGING, READY, OPEN, BROWNOUT }
    public static final long CAPACITY = 40_000_000;
    public static final long OPEN_COST = 20_000_000;
    public static final long HOLD_COST = 20_000;
    public static final int GRACE = 200;

    private long stored;
    private boolean active;
    private int missedTicks;

    public State state() {
        if (active) return missedTicks == 0 ? State.OPEN : State.BROWNOUT;
        if (stored >= OPEN_COST) return State.READY;
        return stored == 0 ? State.OFF : State.CHARGING;
    }

    public long receive(long request, boolean simulate) {
        long amount = Math.clamp(request,0,CAPACITY-stored);
        if (!simulate) stored += amount;
        return amount;
    }

    public boolean open() {
        if (state() != State.READY) return false;
        stored -= OPEN_COST;
        active = true;
        return true;
    }

    public void tick() {
        if (!active) return;
        if (stored >= HOLD_COST) {
            stored -= HOLD_COST;
            missedTicks = 0;
        } else if (++missedTicks >= GRACE) {
            active = false;
            missedTicks = 0;
        }
    }

    public long stored() { return stored; }
    public boolean active() { return active; }
    public int missedTicks() { return missedTicks; }

    public void restore(long energy, boolean running, int missed) {
        if (energy < 0 || energy > CAPACITY || missed < 0 || missed >= GRACE || (!running && missed != 0))
            throw new IllegalArgumentException("Invalid saved Threshold I state");
        stored = energy;
        active = running;
        missedTicks = missed;
    }
}
