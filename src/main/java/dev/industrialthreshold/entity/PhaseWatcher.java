package dev.industrialthreshold.entity;

import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.machine.SuppressorEntity;
import dev.industrialthreshold.reality.StabilityService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

public final class PhaseWatcher extends EncounterMonster {
    public enum Phase { IDLE, STALK, MANIFEST, RETREAT }
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(PhaseWatcher.class, EntityDataSerializers.INT);
    private int phaseTicks;
    private UUID explorer;

    public PhaseWatcher(EntityType<? extends PhaseWatcher> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .22)
                .add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 40);
    }

    UUID explorer() { return explorer; }
    void assign(UUID player) { explorer = player; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, Phase.IDLE.ordinal());
    }

    public Phase phase() { return Phase.values()[entityData.get(PHASE)]; }

    private void enter(Phase phase) {
        if (phase() == phase) return;
        entityData.set(PHASE, phase.ordinal());
        phaseTicks = 0;
        getNavigation().stop();
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server)) return;
        if (server.dimension() != ThresholdTravel.LEVEL_ZERO) { discard(); return; }
        phaseTicks++;
        if (advanceMove(server)) return;
        if (tickCount % 10 != 0) return;
        var player = server.players().stream().filter(p -> !p.isSpectator() && !p.isCreative() && p.isAlive()
                && distanceToSqr(p) <= 40 * 40).min(java.util.Comparator.comparingDouble(p -> distanceToSqr(p))).orElse(null);
        if (player == null) { enter(Phase.IDLE); return; }
        getLookControl().setLookAt(player, 25, 20);
        boolean safe = StabilityService.at(server, player.blockPosition()).safe();
        boolean connected = ThresholdTravel.hasOpenLink(player);
        double distance = distanceToSqr(player);
        if (safe || phase() == Phase.RETREAT && phaseTicks < 100) {
            enter(Phase.RETREAT);
            moveAway(server, player);
            return;
        }
        if (phase() == Phase.IDLE || phase() == Phase.RETREAT) enter(Phase.STALK);
        if (phase() == Phase.STALK) {
            if (connected && (phaseTicks < 80 || ThresholdTravel.nearOpenEntrance(player))) {
                if (distance < 9 * 9) moveAway(server, player);
                else if (distance > 15 * 15) getNavigation().moveTo(player, .70);
                else getNavigation().stop();
                return;
            }
            getNavigation().moveTo(player, .85);
            if (phaseTicks >= 40 && distance <= 12 * 12 && hasLineOfSight(player)) enter(Phase.MANIFEST);
            return;
        }
        if (ThresholdTravel.nearOpenEntrance(player) || phaseTicks >= 180) { enter(Phase.RETREAT); return; }
        approach(player, Move.RAKE, Move.THREAD, 1.05);
    }

    @Override protected boolean canContinue(ServerPlayer target) { return !ThresholdTravel.nearOpenEntrance(target); }
    @Override protected void afterStrike() { enter(Phase.RETREAT); }

    private void moveAway(ServerLevel server, ServerPlayer player) {
        Vec3 direction = position().subtract(player.position()).multiply(1,0,1).normalize();
        Vec3 dest = position().add(direction.scale(7));
        var pos = BlockPos.containing(dest);
        if (server.hasChunkAt(pos) && !StabilityService.at(server, pos).safe())
            getNavigation().moveTo(dest.x, getY(), dest.z, .95);
    }

    @Override public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level() instanceof ServerLevel server && explorer != null) WatcherSpawns.added(server, explorer, getUUID());
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server)) return false;
        if (!source.is(DamageTypes.GENERIC_KILL) && !(source.getEntity() instanceof Player p && p.isCreative())
                && !SuppressorEntity.covers(server, position())) return false;
        return super.hurt(source, amount);
    }

    @Override public net.minecraft.world.entity.Entity changeDimension(net.minecraft.world.level.portal.DimensionTransition transition) {
        return transition.newLevel() == level() ? super.changeDimension(transition) : null;
    }

    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override public boolean canChangeDimensions(Level from, Level to) { return false; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Phase", phase().name());
        tag.putInt("PhaseTicks", phaseTicks);
        if (explorer != null) tag.putUUID("Explorer", explorer);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Phase")) enter(Phase.valueOf(tag.getString("Phase")));
        phaseTicks = Math.clamp(tag.getInt("PhaseTicks"), 0, 180);
        explorer = tag.hasUUID("Explorer") ? tag.getUUID("Explorer") : null;
    }
}
