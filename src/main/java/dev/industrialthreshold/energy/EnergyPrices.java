package dev.industrialthreshold.energy;

/** Converts machine prices to whole FE after applying the world's price factor. */
public final class EnergyPrices {
    public static final double MAX_SCALE = 2.0;

    private EnergyPrices() {}

    public static int scaled(double basePrice, double factor) {
        if (!(factor > 0 && factor <= MAX_SCALE))
            throw new IllegalArgumentException("Energy price factor must be finite and in (0, 2]");
        return Math.toIntExact((long) Math.ceil(basePrice * factor));
    }
}
