package dev.industrialthreshold.machine;

import dev.industrialthreshold.reality.StabilitySolver;

/** Anchor I buffer and power paid for its most recent server tick. */
public final class AnchorController {
    public static final long CAPACITY = 10_000_000L;
    private long stored;
    private int radius = 16;
    private int paid;
    private int demand = StabilitySolver.requiredPower(radius);

    public int receive(int requested, boolean simulate) {
        int accepted = (int) Math.clamp((long) requested, 0L, CAPACITY - stored);
        if (!simulate) stored += accepted;
        return accepted;
    }

    public void tick() {
        demand = StabilitySolver.requiredPower(radius);
        paid = (int) Math.min(stored, demand);
        stored -= paid;
    }

    public void restore(long energy, int radius) {
        if (energy < 0 || energy > CAPACITY) throw new IllegalArgumentException("Invalid anchor buffer");
        demand = StabilitySolver.requiredPower(radius);
        this.radius = radius;
        stored = energy;
        paid = 0;
    }

    public void setRadius(int radius) {
        if (radius == this.radius) return;
        demand = StabilitySolver.requiredPower(radius);
        this.radius = radius;
        paid = 0;
    }

    public double paidFraction() { return (double) paid / demand; }
    public long stored() { return stored; }
    public int radius() { return radius; }
    public int paid() { return paid; }
}
