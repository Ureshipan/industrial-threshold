package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;

@Mod(value = IndustrialThreshold.ID, dist = Dist.CLIENT)
public final class ExpeditionSettings {
    static final ModConfigSpec.DoubleValue VOLUME;
    static final ModConfigSpec.IntValue INTERVAL;
    static final ModConfigSpec.DoubleValue MOTES;
    static final ModConfigSpec.BooleanValue VHS;

    public ExpeditionSettings(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    private static final ModConfigSpec SPEC;
    static {
        var builder = new ModConfigSpec.Builder();
        VOLUME = builder.defineInRange("ambienceVolume", 1.0, 0.0, 1.0);
        INTERVAL = builder.defineInRange("ambienceIntervalSeconds", 24, 8, 180);
        MOTES = builder.defineInRange("ambientMoteDensity", .60, 0.0, 1.0);
        VHS = builder.define("entryTrackingOverlay", true);
        SPEC = builder.build();
    }
}
