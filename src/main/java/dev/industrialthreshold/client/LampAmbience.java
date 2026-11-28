package dev.industrialthreshold.client;

import dev.industrialthreshold.core.ExpeditionSounds;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT)
public final class LampAmbience {
    private LampAmbience() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        var player = client.player;
        var level = client.level;
        if (player == null || level == null || client.isPaused() || level.dimension() != ThresholdTravel.LEVEL_ZERO) return;
        if (player.tickCount % 240 != 0 || player.getY() < 64 || player.getY() >= 69) return;

        int x = Math.floorDiv(player.getBlockX(), 8) * 8 + 4;
        int z = Math.floorDiv(player.getBlockZ(), 8) * 8 + 4;
        var lamp = new BlockPos(x, 69, z);
        if (!level.hasChunkAt(lamp) || level.getBlockState(lamp).getLightEmission(level, lamp) == 0) return;
        level.playLocalSound(x + .5, 69.5, z + .5, ExpeditionSounds.LAMP.get(), SoundSource.AMBIENT, .32f, 1f, false);
    }
}
