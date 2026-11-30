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
        if (player == null || level == null || client.isPaused()) return;
        float volume = ExpeditionSettings.VOLUME.get().floatValue();
        var dimension = level.dimension();
        if (player.tickCount % 50 == 0 && player.isHolding(IndustrialThreshold.PHASE_CRYSTAL.get())) {
            var joint = dev.industrialthreshold.expedition.WarehouseDoor.echo(level,player.blockPosition(),player.isShiftKeyDown());
            if (joint != null && joint.closerThan(player.blockPosition(),7)) {
                double x=joint.getX()+.5, y=joint.getY()+.12, z=joint.getZ()+.5;
                level.addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD,x,y,z,.035,.012,0);
                if (volume > 0) level.playLocalSound(x,y,z,ExpeditionSounds.DOOR_DRAFT.get(),SoundSource.AMBIENT,.5f*volume,1f,false);
            }
        }
        if (volume <= 0) return;
        int cadence = 20 * ExpeditionSettings.INTERVAL.get();
        if (player.tickCount % cadence == 0 && level.random.nextFloat() < .7f) {
            var site = dev.industrialthreshold.expedition.DeepSurvey.of(dimension);
            var sound = site != null ? switch (site) {
                case PIPES -> ExpeditionSounds.PIPE_VENT;
                case STATION -> ExpeditionSounds.CONTACT_ARC;
                case POOLS -> ExpeditionSounds.TILE_DRIP;
                case HILLS -> ExpeditionSounds.HILL_WIND;
            } : dimension == ThresholdTravel.LEVEL_ZERO ? ExpeditionSounds.DUCT_ECHO
                    : dimension == ThresholdTravel.LEVEL_ONE ? ExpeditionSounds.RACK_CREAK
                    : dimension == dev.industrialthreshold.expedition.OriginOperation.ORIGIN ? ExpeditionSounds.ORIGIN_CHORD : null;
            if (sound != null) {
                double angle = level.random.nextDouble() * Math.PI * 2;
                level.playLocalSound(player.getX() + 6 * Math.cos(angle), player.getEyeY(),
                        player.getZ() + 6 * Math.sin(angle), sound.get(), SoundSource.AMBIENT,
                        .48f * volume, .85f + level.random.nextFloat() * .25f, false);
            }
        }
        if (dimension != ThresholdTravel.LEVEL_ZERO || player.tickCount % 240 != 0 || player.getY() < 64 || player.getY() >= 69) return;

        int x = Math.floorDiv(player.getBlockX(), 8) * 8 + 4;
        int z = Math.floorDiv(player.getBlockZ(), 8) * 8 + 4;
        var lamp = new BlockPos(x, 69, z);
        if (!level.hasChunkAt(lamp) || level.getBlockState(lamp).getLightEmission(level, lamp) == 0) return;
        level.playLocalSound(x + .5, 69.5, z + .5, ExpeditionSounds.LAMP.get(), SoundSource.AMBIENT, .32f * volume, 1f, false);
    }
}
