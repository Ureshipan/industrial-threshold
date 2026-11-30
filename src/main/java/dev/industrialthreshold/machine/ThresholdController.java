package dev.industrialthreshold.machine;

import dev.industrialthreshold.energy.EnergyPrices;
import java.util.function.DoubleSupplier;

/** Energy accounting for one server-ticking Threshold I. */
public final class ThresholdController {
    public enum State { OFF, CHARGING, READY, OPEN, BROWNOUT }
    public static final long CAPACITY = 40_000_000;
    public static final long OPEN_COST = 20_000_000;
    public static final long HOLD_COST = 20_000;
    public static final int GRACE = 200;

    private final DoubleSupplier priceFactor;

    public ThresholdController() { this(() -> 1.0); }

    public ThresholdController(DoubleSupplier priceFactor) {
        this.priceFactor = priceFactor;
    }

    public int openingCost() { return EnergyPrices.scaled(OPEN_COST, priceFactor.getAsDouble()); }
    public int holdingCost() { return EnergyPrices.scaled(HOLD_COST, priceFactor.getAsDouble()); }

    private long stored;
    private boolean active;
    private int missedTicks;

    public State state() {
        if (active) return missedTicks == 0 ? State.OPEN : State.BROWNOUT;
        if (stored >= openingCost()) return State.READY;
        return stored == 0 ? State.OFF : State.CHARGING;
    }

    public long receive(long request, boolean simulate) {
        long amount = Math.clamp(request,0,CAPACITY-stored);
        if (!simulate) {
            stored += amount;
            if (trialTicks > 0 && trialTicks <= 20) trialInput += amount;
        }
        return amount;
    }

    private int trialTicks;
    private long trialInput;
    private int measuredInput = -1;

    public boolean startTrial() {
        if (active || trialTicks > 0 || stored < holdingCost()) return false;
        trialTicks = 21; // The first draw makes room even in a full buffer.
        trialInput = 0;
        measuredInput = -1;
        return true;
    }

    public boolean testing() { return trialTicks > 0; }
    public int measuredInput() { return measuredInput; }

    public boolean open() {
        if (testing() || state() != State.READY) return false;
        stored -= openingCost();
        active = true;
        return true;
    }

    public void close() {
        active = false;
        missedTicks = 0;
    }

    public void tick() {
        if (testing()) {
            stored -= Math.min(stored, holdingCost());
            if (--trialTicks == 0) measuredInput = (int)(trialInput / 20);
            return;
        }
        if (!active) return;
        int demand = holdingCost();
        if (stored >= demand) {
            stored -= demand;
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
        trialTicks = 0;
        measuredInput = -1;
        stored = energy;
        active = running;
        missedTicks = missed;
    }
}
