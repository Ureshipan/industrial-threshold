package dev.industrialthreshold.expedition;

import dev.industrialthreshold.core.ExpeditionSounds;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.SurveyRelay;
import dev.industrialthreshold.worldgen.DeepGenerator;
import dev.industrialthreshold.worldgen.DeepProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/** Landmarks follow the same 32-block pipe grid as the level generator. */
public final class PipeSurvey {
    private PipeSurvey() {}

    public static BlockPos nearestJoint(Level level, BlockPos origin) {
        if (level.dimension() != DeepSurvey.PIPES.dimension) return null;
        BlockPos nearest = null;
        double best = 34 * 34;
        for (int x=-1; x<=1; x++) {
            for (int z=-1; z<=1; z++) {
                var pos = new BlockPos((origin.getX() & ~31)+32*x+7,68,(origin.getZ() & ~31)+32*z+7);
                double distance = origin.distSqr(pos);
                if (distance < best && level.hasChunkAt(pos) && level.getBlockState(pos).is(IndustrialThreshold.PIPE.get())) {
                    nearest=pos;
                    best=distance;
                }
            }
        }
        return nearest;
    }

    public static void pulse(ServerPlayer p) {
        if (p.tickCount % 60 != 0) return;
        var level=p.serverLevel();
        var joint=nearestJoint(level,p.blockPosition());
        if (joint == null || !joint.closerThan(p.blockPosition(),16)) return;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(ExpeditionSounds.PIPE_VENT,
                SoundSource.BLOCKS,joint.getX()+.5,joint.getY(),joint.getZ()+.5,.8f,1.15f,level.random.nextLong()));
        level.sendParticles(p,ParticleTypes.CLOUD,false,joint.getX()+.5,joint.getY()-.12,joint.getZ()+.5,5,.12,.05,.12,.016);
    }

    static boolean omitsPipes(ServerPlayer p) {
        return p.serverLevel().getChunkSource().getGenerator() instanceof DeepGenerator g
                && !g.profile().landmarks().contains(DeepProfile.Landmark.PIPEWORK);
    }

    static boolean inRange(ServerPlayer p) {
        if (omitsPipes(p)) return true;
        var pos=nearestJoint(p.serverLevel(),p.blockPosition());
        return pos != null && pos.closerThan(p.blockPosition(),4.1);
    }

    static Component readRelay(ServerPlayer p) {
        var level=p.serverLevel();
        var joint=nearestJoint(level,p.blockPosition());
        if (joint != null) {
            for (var pos : BlockPos.withinManhattan(p.blockPosition(),2,1,2)) {
                if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof SurveyRelay.Node relay && relay.readPipe(level))
                    return Component.translatable("pipe.it.bearing", FieldBearing.toward(p,joint.getX(),joint.getZ()));
            }
        }
        return Component.translatable("pipe.it.listen");
    }
}
