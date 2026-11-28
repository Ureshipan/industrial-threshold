package dev.industrialthreshold.entity;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.reality.StabilityService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID)
public final class WatcherSpawns {
    private static final Map<ServerLevel, Map<UUID, UUID>> OWNERS = new WeakHashMap<>();
    private WatcherSpawns() {}

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof PhaseWatcher watcher) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() != ThresholdTravel.LEVEL_ZERO) { event.setCanceled(true); return; }
        UUID owner = watcher.explorer();
        var owners = OWNERS.get(level);
        if (owner != null && owners != null) {
            UUID existing = owners.get(owner);
            if (existing != null && !existing.equals(watcher.getUUID())) event.setCanceled(true);
        }
    }

    static void added(ServerLevel level, UUID owner, UUID watcher) {
        OWNERS.computeIfAbsent(level, ignored -> new HashMap<>()).put(owner, watcher);
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof PhaseWatcher watcher) || !(event.getLevel() instanceof ServerLevel level)) return;
        var active = OWNERS.get(level);
        if (active != null) {
            active.remove(watcher.explorer(), watcher.getUUID());
            if (active.isEmpty()) OWNERS.remove(level);
        }
    }

    @SubscribeEvent public static void explore(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 100 != Math.floorMod(player.getId(), 100)) return;
        var level = player.serverLevel();
        if (level.dimension() != ThresholdTravel.LEVEL_ZERO || player.isCreative() || player.isSpectator() || !player.isAlive()
                || level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        if (player.getBlockY() < 65 || player.getBlockY() > 68 || StabilityService.at(level, player.blockPosition()).safe()) return;
        var owners = OWNERS.get(level);
        if (owners != null && owners.containsKey(player.getUUID())) return;
        var random = level.getRandom();
        if (random.nextInt(4) != 0) return;
        for (int attempt = 0; attempt < 3; attempt++) {
            int x = Math.floorDiv(player.getBlockX() + random.nextInt(49) - 24, 8) * 8 + 4;
            int z = Math.floorDiv(player.getBlockZ() + random.nextInt(49) - 24, 8) * 8 + 4;
            var pos = new BlockPos(x,65,z);
            if (!level.isPositionEntityTicking(pos) || StabilityService.at(level, pos).value() >= .65
                    || level.getNearestPlayer(x + .5,65,z + .5,12,false) != null) continue;
            int sx = Math.floorDiv(x,64)*64, sz = Math.floorDiv(z,64)*64;
            if (!level.getEntitiesOfClass(PhaseWatcher.class, new AABB(sx,level.getMinBuildHeight(),sz,
                    sx+64,level.getMaxBuildHeight(),sz+64)).isEmpty()) continue;
            if (!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)) continue;
            var watcher = IndustrialThreshold.WATCHER.get().create(level);
            if (watcher == null) return;
            watcher.moveTo(x + .5,65,z + .5,random.nextFloat()*360,0);
            if (!level.noCollision(watcher) || level.containsAnyLiquid(watcher.getBoundingBox())) continue;
            watcher.assign(player.getUUID());
            level.addFreshEntity(watcher);
            return;
        }
    }
}
