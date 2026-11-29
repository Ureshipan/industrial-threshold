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

    public ExpeditionSettings(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    private static final ModConfigSpec SPEC;
    static {
        var builder = new ModConfigSpec.Builder();
        VOLUME = builder.defineInRange("ambienceVolume", 1.0, 0.0, 1.0);
        INTERVAL = builder.defineInRange("ambienceIntervalSeconds", 24, 8, 180);
        SPEC = builder.build();
    }
}
