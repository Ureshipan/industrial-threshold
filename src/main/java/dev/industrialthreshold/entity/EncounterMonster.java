package dev.industrialthreshold.entity;

import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import dev.industrialthreshold.core.ExpeditionSounds;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** The server commits to a bearing during the tell. Stepping out of it avoids the strike. */
public abstract class EncounterMonster extends Monster {
    public enum Move {
        REST(0,0,0), RAKE(16,2.7,.42), THREAD(28,6,.94),
        HAMMER(24,3.3,.60), GROUND(34,5,-1),
        TALONS(14,2.6,.62), SWOOP(22,5,.85);

        public final int windup;
        public final double reach, cone;
        Move(int windup, double reach, double cone) {
            this.windup = windup;
            this.reach = reach;
            this.cone = cone;
        }

        public boolean reaches(double distance, double facingDot, boolean grounded, double heightDifference) {
            if (distance > reach || this == REST) return false;
            return this == GROUND ? grounded && Math.abs(heightDifference) < 1.2 : facingDot >= cone;
        }
    }

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(EncounterMonster.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(EncounterMonster.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> BEARING = SynchedEntityData.defineId(EncounterMonster.class, EntityDataSerializers.FLOAT);
    private long readyAt;
    private boolean alternate;
    private boolean struck;
    private java.util.UUID intended;

    protected EncounterMonster(EntityType<? extends Monster> type, Level level) { super(type,level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE,0);
        builder.define(START,0L);
        builder.define(BEARING,0f);
    }

    public Move move() { return Move.values()[entityData.get(MOVE)]; }
    public float moveAge(float partial) { return level().getGameTime() - entityData.get(START) + partial; }

    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        if (this instanceof PhaseWatcher) return ExpeditionSounds.WATCHER_BREATH.get();
        return getType() == dev.industrialthreshold.core.IndustrialThreshold.ARCHITECT.get()
                ? ExpeditionSounds.ARCHITECT_JOINT.get() : ExpeditionSounds.HOLLOW_CALL.get();
    }

    @Override public int getAmbientSoundInterval() { return 180; }

    protected void approach(ServerPlayer player, Move near, Move far, double speed) {
        double distance = distanceTo(player);
        Move choice = distance > near.reach ? far : alternate ? far : near;
        if (level().getGameTime() >= readyAt && distance <= choice.reach && hasLineOfSight(player)) {
            alternate = choice == near;
            intended = player.getUUID();
            struck = false;
            getNavigation().stop();
            Vec3 offset = player.position().subtract(position());
            entityData.set(BEARING,(float)Math.toDegrees(Math.atan2(-offset.x,offset.z)));
            entityData.set(START,level().getGameTime());
            entityData.set(MOVE,choice.ordinal());
            playSound(switch (choice) {
                case GROUND, HAMMER -> ExpeditionSounds.ARCHITECT_TELL.get();
                case TALONS, SWOOP -> ExpeditionSounds.TALON_TELL.get();
                default -> ExpeditionSounds.WATCHER_TELL.get();
            },.65f, choice == far ? .8f : 1.25f);
        } else getNavigation().moveTo(player,speed);
    }

    protected void cancelMove() {
        if (move() != Move.REST) {
            entityData.set(MOVE,0);
            readyAt = level().getGameTime()+20;
        }
    }

    /** Returns true throughout windup and recovery, including a missed strike. */
    protected boolean advanceMove(ServerLevel level) {
        Move move = move();
        if (move == Move.REST) return false;
        var target = intended == null ? null : level.getPlayerByUUID(intended);
        if (!(target instanceof ServerPlayer player) || !canContinue(player) || !target.isAlive() || target.isSpectator() || target.isCreative()
                || dev.industrialthreshold.reality.StabilityService.at(level,target.blockPosition()).safe()) {
            cancelMove();
            return false;
        }
        float yaw = entityData.get(BEARING);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        int age = (int)moveAge(0);
        Vec3 forward = Vec3.directionFromRotation(0,yaw);
        if (move == Move.SWOOP && age == move.windup) setDeltaMovement(forward.scale(1.05).add(0,.24,0));
        boolean impact = move == Move.SWOOP ? age >= move.windup && age <= move.windup+6 && distanceTo(target)<=2.25
                : age >= move.windup;
        if (impact && !struck) {
            struck = true;
            if (move == Move.THREAD) {
                Vec3 start = position().add(0,getBbHeight()*.66,0);
                Vec3 end = start.add(forward.scale(move.reach));
                var trace = level.clip(new net.minecraft.world.level.ClipContext(start,end,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE,this));
                for (double offset=.35; offset<start.distanceTo(trace.getLocation()); offset+=.35) {
                    Vec3 point = start.add(forward.scale(offset));
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                            point.x,point.y,point.z,1,0,0,0,0);
                }
            }
            if (move == Move.GROUND) {
                for (int i=0;i<32;i++) {
                    double theta = Math.PI*i/16;
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF,
                            getX()+move.reach*Math.cos(theta),getY()+.1,getZ()+move.reach*Math.sin(theta),1,0,0,0,0);
                }
            }
            Vec3 delta = target.position().subtract(position());
            boolean hit = hasLineOfSight(target) && move.reaches(distanceTo(target),
                    delta.multiply(1,0,1).normalize().dot(forward),target.onGround(),delta.y);
            if (hit && doHurtTarget(target)) {
                switch (move) {
                    case HAMMER, GROUND -> target.knockback(.8,-delta.x,-delta.z);
                    case THREAD -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,35));
                    case TALONS -> target.addEffect(new MobEffectInstance(MobEffects.DARKNESS,32));
                    default -> {}
                }
            }
        }
        if (age >= move.windup+18) {
            cancelMove();
            readyAt = level.getGameTime()+28;
            afterStrike();
        }
        return true;
    }
    protected boolean canContinue(ServerPlayer target) { return true; }
    protected void afterStrike() {}
}
