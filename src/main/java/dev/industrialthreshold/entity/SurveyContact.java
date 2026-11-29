package dev.industrialthreshold.entity;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.DeepSurvey;
import dev.industrialthreshold.machine.SuppressorEntity;
import dev.industrialthreshold.research.DiscoveryClaims;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;

import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID)
public final class SurveyContact extends EncounterMonster {
    public SurveyContact(EntityType<? extends EncounterMonster> type, Level level) { super(type,level); }
    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes(boolean architect) {
        return net.minecraft.world.entity.monster.Monster.createMonsterAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, architect ? 32 : 18)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, architect ? 7 : 5)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, architect ? .21 : .28)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE, 32);
    }

    private boolean architect() { return getType() == IndustrialThreshold.ARCHITECT.get(); }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof SurveyContact mob && event.getLevel() instanceof ServerLevel level
                && level.dimension() != (mob.architect() ? DeepSurvey.STATION : DeepSurvey.HILLS).dimension)
            event.setCanceled(true);
    }

    public static void encounter(ServerPlayer player, boolean architect) {
        var level = player.serverLevel();
        if (level.dimension() != (architect ? DeepSurvey.STATION : DeepSurvey.HILLS).dimension
                || level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL
                || !level.getEntitiesOfClass(SurveyContact.class,player.getBoundingBox().inflate(64)).isEmpty()) return;
        var facing = player.getDirection();
        for (int attempt = 0; attempt < 4; attempt++, facing = facing.getClockWise()) {
            var pos = player.blockPosition().relative(facing,8);
            if (!level.hasChunkAt(pos)) continue;
            if (!architect) pos = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
            var landing = dev.industrialthreshold.expedition.ThresholdTravel.landingNear(level,pos,true);
            if (landing.isEmpty() || dev.industrialthreshold.reality.StabilityService.at(level,landing.get()).safe()) continue;
            var contact = (architect ? IndustrialThreshold.ARCHITECT : IndustrialThreshold.DUSK).get().create(level);
            if (contact == null) return;
            contact.setPos(landing.get().getBottomCenter());
            contact.setTarget(player);
            level.addFreshEntity(contact);
            return;
        }
    }
    @SubscribeEvent public static void atmosphere(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(level.getChunkSource().getGenerator() instanceof dev.industrialthreshold.worldgen.DeepGenerator generator)) return;
        var profile = generator.profile();
        long now = level.getGameTime();
        boolean ambient = now % 360 == 0;
        boolean dusk = level.dimension() == DeepSurvey.HILLS.dimension && profile.encounterInterval() > 0
                && level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)
                && now % profile.encounterInterval() == 0 && !DeepSurvey.daylight(level);
        if (!ambient && !dusk) return;
        for (var player : level.players()) {
            if (ambient) player.playNotifySound(profile.ambience(),net.minecraft.sounds.SoundSource.AMBIENT,.18f,.85f);
            if (dusk && player.isAlive() && !player.isCreative() && !player.isSpectator()) encounter(player,false);
        }
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        if (architect() && level() instanceof ServerLevel server && source.getEntity() instanceof net.minecraft.world.entity.player.Player p
                && !p.isCreative() && !SuppressorEntity.covers(server,position())) return false;
        return super.hurt(source,amount);
    }
    @Override public void die(DamageSource source) {
        if (architect() && level() instanceof ServerLevel server && getKillCredit() instanceof ServerPlayer
                && SuppressorEntity.covers(server,position())) {
            var ledger = DiscoveryClaims.get(server);
            if (ledger.unlocked("industrial_threshold:signature_3"))
                ledger.complete("industrial_threshold:architect","industrial_threshold:architect");
        }
        super.die(source);
    }
    @Override public boolean canUsePortal(boolean passengers) { return false; }
    @Override protected boolean canContinue(ServerPlayer target) { return architect() || !DeepSurvey.daylight(target.serverLevel()); }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server) || advanceMove(server)) return;
        if (tickCount % 5 != 0) return;
        var prey = server.players().stream().filter(p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
                && distanceToSqr(p) < 32*32 && !dev.industrialthreshold.reality.StabilityService.at(server,p.blockPosition()).safe())
                .min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (prey == null) { getNavigation().stop(); return; }
        getLookControl().setLookAt(prey,30,25);
        if (!architect() && DeepSurvey.daylight(server)) {
            var away = position().subtract(prey.position()).multiply(1,0,1).normalize().scale(6);
            getNavigation().moveTo(getX()+away.x,getY(),getZ()+away.z,1.1);
            return;
        }
        approach(prey,architect() ? Move.HAMMER : Move.TALONS,architect() ? Move.GROUND : Move.SWOOP,architect() ? .82 : 1.15);
    }
}
