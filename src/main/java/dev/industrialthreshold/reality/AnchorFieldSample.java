package dev.industrialthreshold.reality;

/** Power paid toward the current 20-tick field update, transient across block entity loads. */
public final class AnchorFieldSample {
    public static final int PERIOD = 20;
    private long window;
    private int radius;
    private int demand;
    private long paid;

    public void record(long tick, int radius, int demand, int paidThisTick) {
        // Post-tick sampling on tick 20 includes ticks 1 through 20.
        long currentWindow = Math.floorDiv(tick - 1, PERIOD);
        if (window != currentWindow || this.radius != radius || this.demand != demand) {
            window = currentWindow;
            this.radius = radius;
            this.demand = demand;
            paid = 0;
        }
        paid += paidThisTick;
    }

    public double paidFraction() {
        return demand == 0 ? 0 : (double) paid / ((long) PERIOD * demand);
    }

    public void clear() {
        paid = 0;
        demand = 0;
    }
}
