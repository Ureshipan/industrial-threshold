package dev.industrialthreshold.research;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.worldgen.LevelZeroGenerator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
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
        if (level.dimension() != ThresholdTravel.LEVEL_ZERO || player.getBlockY() < 65 || player.getBlockY() > 68) {
            return Component.translatable("scanner.industrial_threshold.quiet");
        }
        var plan = LevelZeroGenerator.plan(level.getChunkSource().randomState(), player.getBlockX(), player.getBlockZ());
        var site = plan.site();
        int dx = player.getBlockX() - site.x(), dz = player.getBlockZ() - site.z();
        int distanceSquared = dx * dx + dz * dz;
        if (distanceSquared > 36) {
            return Component.translatable(distanceSquared <= 576 ? "scanner.industrial_threshold.weak" : "scanner.industrial_threshold.quiet");
        }
        if (Math.floorDiv(player.getBlockX(), 8) != Math.floorDiv(site.x(), 8)
                || Math.floorDiv(player.getBlockZ(), 8) != Math.floorDiv(site.z(), 8)) {
            return Component.translatable("scanner.industrial_threshold.strong");
        }
        long address = net.minecraft.world.level.ChunkPos.asLong(plan.sectorX(), plan.sectorZ());
        var claims = DiscoveryClaims.get(level);
        if (!claims.available()) return Component.translatable("scanner.industrial_threshold.unavailable");
        if (claims.contains(address)) return Component.translatable("scanner.industrial_threshold.recorded");
        if (player.getInventory().getFreeSlot() < 0) return Component.translatable("scanner.industrial_threshold.full");
        var sample = IndustrialThreshold.SAMPLE.toStack();
        var tag = new CompoundTag();
        tag.putLong("LevelZeroSectorV1", address);
        tag.putString("SampleType", IndustrialThreshold.ID + ":" + site.discovery().path);
        CustomData.set(DataComponents.CUSTOM_DATA, sample, tag);
        var name = Component.translatable("sample.industrial_threshold." + site.discovery().path);
        sample.set(DataComponents.ITEM_NAME, name);
        if (!player.getInventory().add(sample)) return Component.translatable("scanner.industrial_threshold.full");
        claims.record(address);
        return Component.translatable("scanner.industrial_threshold.collected", name);
    }
}
