package dev.industrialthreshold.machine;

import dev.industrialthreshold.reality.StabilitySolver;

/** Anchor I buffer and power paid for its most recent server tick. */
public final class AnchorController {
    public static final int CAPACITY = 10_000_000;
    private int stored;
    private int radius = 16;
    private int paid;
    private int demand = StabilitySolver.requiredPower(radius);

    public int receive(int requested, boolean simulate) {
        int accepted = Math.clamp(requested, 0, CAPACITY - stored);
        if (!simulate) stored += accepted;
        return accepted;
    }

    public void tick() {
        demand = StabilitySolver.requiredPower(radius);
        paid = Math.min(stored, demand);
        stored -= paid;
    }

    public void restore(int energy, int radius) {
        if (energy < 0 || energy > CAPACITY) throw new IllegalArgumentException("Invalid anchor buffer");
        demand = StabilitySolver.requiredPower(radius);
        this.radius = radius;
        stored = energy;
        paid = 0;
    }

    public double paidFraction() { return (double) paid / demand; }
    public int stored() { return stored; }
    public int radius() { return radius; }
    public int paid() { return paid; }
}
