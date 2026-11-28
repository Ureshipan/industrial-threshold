package dev.industrialthreshold.research;

import dev.industrialthreshold.core.ExpeditionSounds;
import net.minecraft.sounds.SoundSource;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.worldgen.LevelZeroGenerator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class FieldScanner extends Item {
    public FieldScanner(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
        var scanner = user.getItemInHand(hand);
        if (user instanceof ServerPlayer player && !player.getCooldowns().isOnCooldown(this)) {
            player.getCooldowns().addCooldown(this, 20);
            player.displayClientMessage(scan(player), true);
        }
        return InteractionResultHolder.sidedSuccess(scanner, world.isClientSide);
    }

    private static Component scan(ServerPlayer player) {
        var level = player.serverLevel();
        if (level.dimension()==dev.industrialthreshold.expedition.OriginOperation.ORIGIN) return dev.industrialthreshold.expedition.OriginJourney.scan(player);
        var deep = dev.industrialthreshold.expedition.DeepSurvey.of(level.dimension());
        if (deep != null) return deep.scan(player);
        if (level.dimension() == ThresholdTravel.LEVEL_ONE) return dev.industrialthreshold.expedition.WarehouseSurvey.scan(player);
        if (level.dimension() != ThresholdTravel.LEVEL_ZERO || player.getBlockY() < 65 || player.getBlockY() > 68) {
            return Component.translatable("scanner.industrial_threshold.quiet");
        }
        var plan = LevelZeroGenerator.plan(level.getChunkSource().randomState(), player.getBlockX(), player.getBlockZ());
        var site = plan.site();
        int dx = player.getBlockX() - site.x(), dz = player.getBlockZ() - site.z();
        int distanceSquared = dx * dx + dz * dz;
        int strength = distanceSquared > 576 ? 0 : Math.max(1, 100 - (int)(Math.sqrt(distanceSquared) * 4));
        int bearing = strength == 0 ? 0 : (int)Math.round(Math.toDegrees(Math.atan2(dx, -dz)));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new SignalReading(strength, bearing));
        if (distanceSquared > 36) {
            if (distanceSquared > 576) return Component.translatable("scanner.industrial_threshold.quiet");
            player.playNotifySound(ExpeditionSounds.RESPONSE.get(), SoundSource.PLAYERS, .35f, .85f);
            return Component.translatable("scanner.industrial_threshold.weak");
        }
        if (Math.floorDiv(player.getBlockX(), 8) != Math.floorDiv(site.x(), 8)
                || Math.floorDiv(player.getBlockZ(), 8) != Math.floorDiv(site.z(), 8)) {
            player.playNotifySound(ExpeditionSounds.RESPONSE.get(), SoundSource.PLAYERS, .45f, 1.15f);
            return Component.translatable("scanner.industrial_threshold.strong");
        }
        long address = net.minecraft.world.level.ChunkPos.asLong(plan.sectorX(), plan.sectorZ());
        var claims = DiscoveryClaims.get(level);
        if (!claims.available()) return Component.translatable("scanner.industrial_threshold.unavailable");
        dev.industrialthreshold.expedition.ExpeditionJournal.discover(player, site.discovery());
        if (claims.contains(address)) return Component.translatable("scanner.industrial_threshold.recorded");
        if (player.getInventory().getFreeSlot() < 0) return Component.translatable("scanner.industrial_threshold.full");
        var sample = AnomalySample.collect(address, site.discovery());
        var name = sample.getHoverName();
        if (!player.getInventory().add(sample)) return Component.translatable("scanner.industrial_threshold.full");
        claims.record(address);
        dev.industrialthreshold.expedition.ExpeditionJournal.remind(player);
        player.playNotifySound(ExpeditionSounds.SAMPLE.get(), SoundSource.PLAYERS, .45f, 1);
        return Component.translatable("scanner.industrial_threshold.collected", name);
    }
}
