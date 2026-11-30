package dev.industrialthreshold.core;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class EnergyConfig {
    public enum Profile {
        STANDARD(1), RTG(0.25);

        private final double multiplier;
        Profile(double multiplier) { this.multiplier = multiplier; }
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.EnumValue<Profile> PROFILE = BUILDER
            .comment("Price preset for powered machines. RTG uses one quarter of STANDARD prices.")
            .worldRestart().defineEnum("profile", Profile.STANDARD);
    private static final ModConfigSpec.DoubleValue SCALE = BUILDER
            .comment("Positive cost multiplier. At 2 the STANDARD opening cost fills the entire Threshold I buffer.")
            .worldRestart().defineInRange("energyScale", 1.0, Double.MIN_NORMAL, dev.industrialthreshold.energy.EnergyPrices.MAX_SCALE);
    public enum Device {
        GATE, ANCHOR, SUPPRESSOR, LABORATORY, RELAY, DRILL, ORIGIN;

        public double factor() {
            return Math.min(dev.industrialthreshold.energy.EnergyPrices.MAX_SCALE, EnergyConfig.factor() * SCALES.get(this).get());
        }
    }

    private static final java.util.EnumMap<Device, ModConfigSpec.DoubleValue> SCALES = new java.util.EnumMap<>(Device.class);
    static {
        BUILDER.push("machines");
        for (Device device : Device.values()) {
            SCALES.put(device, BUILDER.worldRestart().defineInRange(device.name().toLowerCase(java.util.Locale.ROOT), 1.0, 0.01, 2.0));
        }
        BUILDER.pop();
    }
    public static final ModConfigSpec.DoubleValue SHIFT_CHANCE = BUILDER.defineInRange("departureShiftChance", .45, 0.0, 1.0);
    public static final ModConfigSpec.IntValue SHIFT_LIMIT = BUILDER.defineInRange("departureShiftLimit", 1, 0, 4);
    public static final ModConfigSpec.IntValue SHIFT_INTERVAL = BUILDER.defineInRange("departureShiftCooldownSeconds", 180, 0, 86400);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private EnergyConfig() {}

    public static double factor() { return PROFILE.get().multiplier * SCALE.get(); }
}
