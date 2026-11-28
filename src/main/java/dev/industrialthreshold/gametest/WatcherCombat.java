package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.entity.PhaseWatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

final class WatcherCombat {
    private final GameTestHelper test;
    private final ServerLevel level;
    private PhaseWatcher watcher;
    private ServerPlayer fighter;

    WatcherCombat(GameTestHelper test, ServerLevel level) { this.test = test; this.level = level; }

    void prepare() {
        var overworld = level.getServer().overworld();
        var misplaced = IndustrialThreshold.WATCHER.get().create(overworld);
        misplaced.moveTo(264.5, 193, 264.5);
        test.assertTrue(!overworld.addFreshEntity(misplaced), "watcher spawned in Overworld");
        watcher = IndustrialThreshold.WATCHER.get().create(level);
        watcher.setNoAi(true);
        watcher.setNoGravity(true);
        watcher.setPersistenceRequired();
        watcher.moveTo(397.5,94.5,392.5);
        test.assertTrue(level.addFreshEntity(watcher), "watcher failed to spawn in Level 0");
        var transition = new DimensionTransition(overworld, new Vec3(264,193,264), Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING);
        test.assertTrue(watcher.changeDimension(transition) == null && !watcher.isRemoved(), "watcher escaped Level 0");
        fighter = SurvivalPlayers.join(test);
        fighter.teleportTo(level, 396.5,94.5,392.5,0,0);
        level.setBlockAndUpdate(new BlockPos(396,93,392), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        fighter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        immune();
    }

    private void swing() {
        watcher.invulnerableTime = 0;
        fighter.attack(watcher);
    }

    void immune() {
        float health = watcher.getHealth();
        swing();
        test.assertTrue(watcher.getHealth() == health, "sword bypassed unpowered field");
    }

    void vulnerable() {
        float health = watcher.getHealth();
        swing();
        test.assertTrue(watcher.getHealth() < health, "sword failed in active field");
    }

    void finish() {
        watcher.setHealth(.1f);
        swing();
        test.assertTrue(watcher.isDeadOrDying(), "powered field did not allow final blow");
        level.getServer().getPlayerList().remove(fighter);
        com.mojang.logging.LogUtils.getLogger().info("M3_WATCHER_COMBAT_VERIFIED survival_sword=true");
    }
}
