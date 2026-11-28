package dev.industrialthreshold.reality;

/** Chunk-centre stability calculations. The caller advances the field once per 20 game ticks. */
public final class StabilitySolver {
    private StabilitySolver() {}

    public static int requiredPower(int radius) {
        return requiredPower(radius, 1.0);
    }

    public static int requiredPower(int radius, double factor) {
        if (radius < 16 || radius > 64) throw new IllegalArgumentException("Anchor I radius must be 16..64");
        return dev.industrialthreshold.energy.EnergyPrices.scaled(3125 * radius * radius / 256.0, factor);
    }

    public static double contribution(double distance, int radius, double paidFraction) {
        return Math.max(0, 1 - distance / radius) * Math.clamp(paidFraction, 0, 1);
    }

    public static double target(double baseline, double... contributions) {
        double remainder = 1 - baseline;
        for (double contribution : contributions) remainder *= 1 - contribution;
        return Math.clamp(1 - remainder, 0, 1);
    }

    public static double step(double current, double target) {
        return Math.clamp(target, current - .04, current + .08);
    }

    public static boolean safe(boolean previouslySafe, double stability) {
        return previouslySafe ? stability > .65 : stability >= .8;
    }
}
