package dev.industrialthreshold.energy;

/** One budget shared by all faces, push and pull, on the server thread. */
public final class PortBudget {
    private long tick = Long.MIN_VALUE;
    private int used;
    private int previous;

    public int transfer(long now, int request, int limit, boolean simulate) {
        int spent = now == tick ? used : 0;
        int accepted = Math.clamp(request, 0, Math.max(0, limit - spent));
        if (!simulate && accepted > 0) {
            if (tick != now) previous = lastTick(now);
            tick = now;
            used = spent + accepted;
        }
        return accepted;
    }

    public static int feView(long value) {
        return Math.clamp(value, 0, Integer.MAX_VALUE);
    }

    public int lastTick(long now) {
        if (tick == now) return previous;
        return tick == now - 1 ? used : 0;
    }

    public long tick() { return tick; }
    public int used() { return used; }

    public void restore(long savedTick, int spent) {
        previous = 0;
        tick = savedTick;
        used = Math.max(0, spent);
    }
}
