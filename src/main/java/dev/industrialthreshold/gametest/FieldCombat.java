package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.entity.PhaseWatcher;
import dev.industrialthreshold.machine.SuppressorEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class FieldCombat {
    private final GameTestHelper test;
    private final ServerPlayer player;
    private final BlockPos gateway;
    private final BlockPos suppressor;
    private final BlockPos switchPos;
    private PhaseWatcher target;
    private int hits;

    FieldCombat(GameTestHelper test, ServerPlayer player) {
        this.test = test;
        this.player = player;
        var arrival = player.blockPosition();
        gateway = arrival.west();
        suppressor = gateway.north();
        switchPos = arrival.north();
    }

    private void select(Item item) {
        var inventory = player.getInventory();
        int slot = inventory.findSlotMatchingItem(new ItemStack(item));
        test.assertTrue(slot >= 0, "missing combat equipment " + item);
        if (Inventory.isHotbarSlot(slot)) inventory.selected = slot;
        else inventory.pickSlot(slot);
    }

    private void use(ServerLevel level, BlockPos pos, Direction face) {
        test.assertTrue(player.canInteractWithBlock(pos, 0), "combat device out of reach " + pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, .5), face, pos, false);
        var result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        LogUtils.getLogger().info("M3_FIELD_USE target={} result={} hand={} above={}", pos, result, player.getMainHandItem(),
                level.getBlockState(pos.above()));
    }

    void deploy() {
        var level = player.serverLevel();
        select(IndustrialThreshold.GATEWAY.asItem());
        use(level, gateway.below(), Direction.UP);
        test.assertTrue(player.getMainHandItem().isEmpty(), "remote gateway not placed");
        player.setShiftKeyDown(true);
        use(level, gateway, Direction.UP);
        player.setShiftKeyDown(false);
        select(IndustrialThreshold.SUPPRESSOR.asItem());
        use(level, suppressor.below(), Direction.UP);
        test.assertTrue(level.getBlockEntity(suppressor) instanceof SuppressorEntity
                && player.getInventory().countItem(IndustrialThreshold.SUPPRESSOR.asItem()) == 0, "crafted suppressor not placed");
    }

    void checkCharge() {
        var device = (SuppressorEntity) player.serverLevel().getBlockEntity(suppressor);
        test.assertTrue(device != null && device.getEnergyStored() >= 3_000_000, "waiting for gateway delivery");
    }

    void beginFight() {
        var level = player.serverLevel();
        var feet = player.blockPosition().east(2);
        target = IndustrialThreshold.WATCHER.get().create(level);
        target.moveTo(Vec3.atBottomCenterOf(feet));
        // This encounter isolates damage and FE accounting. The separate watcher scenario exercises pursuit.
        target.setNoAi(true);
        target.setPersistenceRequired();
        test.assertTrue(level.noCollision(target) && level.addFreshEntity(target), "failed to start controlled encounter");
        select(Items.DIAMOND_SWORD);
        player.attack(target);
        test.assertTrue(target.getHealth() == target.getMaxHealth(), "unpowered hit damaged watcher");
        select(Items.REDSTONE_BLOCK);
        use(level, switchPos.below(), Direction.UP);
        select(Items.DIAMOND_SWORD);
    }

    boolean fight() {
        player.connection.tick();
        if (target.isDeadOrDying()) return true;
        if (!player.canInteractWithEntity(target, 0)) {
            var approach = target.position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(.18);
            player.move(net.minecraft.world.entity.MoverType.PLAYER, approach);
            return false;
        }
        if (player.getAttackStrengthScale(0) < 1 || target.invulnerableTime > 0) return false;
        test.assertTrue(SuppressorEntity.covers(player.serverLevel(), target.position()), "combat field lost power");
        float before = target.getHealth();
        player.attack(target);
        test.assertTrue(target.getHealth() < before, "powered hit did not damage watcher");
        hits++;
        if (target.isDeadOrDying()) LogUtils.getLogger().info("M3_FIELD_COMBAT_OK swordHits={} maxHealth={}", hits, target.getMaxHealth());
        return target.isDeadOrDying();
    }
}
