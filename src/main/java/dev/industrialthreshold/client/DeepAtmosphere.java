package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.DeepSurvey;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID,value = Dist.CLIENT)
public final class DeepAtmosphere {
    @SubscribeEvent public static void airColour(ViewportEvent.ComputeFogColor event) {
        var level = Minecraft.getInstance().level;
        if (level == null || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        var site = DeepSurvey.of(level.dimension());
        if (site == null || site == DeepSurvey.HILLS) return;
        int color = switch (site) {
            case PIPES -> 0x352b24;
            case STATION -> 0x25282a;
            case POOLS -> 0x83aba7;
            default -> throw new IllegalStateException();
        };
        event.setRed((color >> 16)/255f);
        event.setGreen(((color >> 8) & 255)/255f);
        event.setBlue((color & 255)/255f);
    }
}
