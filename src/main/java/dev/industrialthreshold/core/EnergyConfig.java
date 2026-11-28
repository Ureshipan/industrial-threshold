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
    public static final ModConfigSpec SPEC = BUILDER.build();

    private EnergyConfig() {}

    public static double factor() { return PROFILE.get().multiplier * SCALE.get(); }
}
