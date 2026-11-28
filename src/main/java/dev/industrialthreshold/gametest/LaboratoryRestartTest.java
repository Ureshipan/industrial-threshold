package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.LaboratoryEntity;
import dev.industrialthreshold.research.DiscoveryClaims;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

final class LaboratoryRestartTest {
    private static final BlockPos POS = new BlockPos(266, 197, 264);
    private static final String EFFECT = "industrial_threshold:signal_record";

    static void start(GameTestHelper test, ServerPlayer player, Map<String, ItemStack> samples) {
        var level = test.getLevel();
        level.setChunkForced(16,16,true);
        level.setBlockAndUpdate(POS, IndustrialThreshold.LAB.get().defaultBlockState());
        level.setBlockAndUpdate(POS.east(), IndustrialThreshold.LAB.get().defaultBlockState());
        player.teleportTo(level, POS.getX()+.5, POS.getY(), POS.getZ()+2, 0, 0);
        var phase = samples.get("industrial_threshold:phase_trace");
        use(player, POS, phase);
        test.assertTrue(!phase.isEmpty(), "missing prerequisite consumed phase trace");
        var signal = samples.get("industrial_threshold:signal");
        var duplicate = signal.copy();
        use(player, POS, signal);
        test.assertTrue(signal.isEmpty(), "laboratory did not reserve signal");
        player.setShiftKeyDown(true);
        use(player, POS, ItemStack.EMPTY);
        test.assertTrue(player.containerMenu instanceof dev.industrialthreshold.machine.PowerMenu, "laboratory monitor did not open");
        var panel = (dev.industrialthreshold.machine.PowerMenu)player.containerMenu;
        test.assertTrue(panel.get(dev.industrialthreshold.machine.PowerMenu.Meter.WORK_PRICE) == 25000
                && panel.get(dev.industrialthreshold.machine.PowerMenu.Meter.DURATION) == 600, "wrong laboratory telemetry");
        player.closeContainer();
        player.setShiftKeyDown(false);
        use(player, POS.east(), duplicate);
        test.assertTrue(!duplicate.isEmpty(), "second laboratory accepted duplicate");
        var chestPos = POS.west();
        level.setBlockAndUpdate(chestPos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        var chest = (net.minecraft.world.Container)level.getBlockEntity(chestPos);
        chest.setItem(0, samples.get("industrial_threshold:recurring_room"));
        chest.setItem(1, phase);
        var lab = (LaboratoryEntity)level.getBlockEntity(POS);
        test.assertTrue(lab.receiveEnergy(49_999, false) == 49_999, "laboratory intake");
    }

    private static void use(ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false);
        player.gameMode.useItemOn(player, player.serverLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    static ItemStack calibrate(GameTestHelper test) {
        var level = test.getLevel();
        var operator = test.makeMockServerPlayerInLevel();
        try {
            operator.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var pos = POS.east();
            operator.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 2);
            use(operator, pos, new ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD));
            return operator.getMainHandItem().copy();
        } finally {
            level.getServer().getPlayerList().remove(operator);
        }
    }

    static void paused(GameTestHelper test) {
        var level = test.getLevel();
        var lab = (LaboratoryEntity)level.getBlockEntity(POS);
        var data = lab.saveWithoutMetadata(level.registryAccess());
        test.assertTrue(data.getInt("Remaining") == 599 && lab.getEnergyStored() == 24_999, "expected one paid tick");
        test.assertTrue(!DiscoveryClaims.get(level).unlocked(EFFECT), "premature research");
    }

    static void restored(GameTestHelper test) {
        test.getLevel().setChunkForced(16,16,true);
        test.getLevel().getChunkAt(POS);
        paused(test);
    }

    static void nextAnalysis(GameTestHelper test, int slot) {
        var level = test.getLevel();
        var chest = (net.minecraft.world.Container)level.getBlockEntity(POS.west());
        var sample = chest.removeItemNoUpdate(slot);
        chest.setChanged();
        var operator = test.makeMockServerPlayerInLevel();
        try {
            operator.setPos(POS.getX() + .5, POS.getY(), POS.getZ() + 2);
            use(operator, POS, sample);
            test.assertTrue(sample.isEmpty(), "next analysis rejected saved sample");
        } finally {
            level.getServer().getPlayerList().remove(operator);
        }
    }

    static void payScaled(GameTestHelper test, String effect) {
        var level = test.getLevel();
        var lab = (LaboratoryEntity)level.getBlockEntity(POS);
        if (!DiscoveryClaims.get(level).unlocked("industrial_threshold:" + effect)) {
            var tag = lab.saveWithoutMetadata(level.registryAccess());
            test.assertTrue(tag.getInt("Price") == 9375, "unexpected scaled price");
            lab.receiveEnergy(9375 - lab.getEnergyStored(), false);
            test.fail("waiting for " + effect);
        }
        test.assertTrue(lab.getEnergyStored() == 0, "incorrect scaled payment");
    }

    static void finish(GameTestHelper test) {
        var level = test.getLevel();
        var lab = (LaboratoryEntity)level.getBlockEntity(POS);
        if (!DiscoveryClaims.get(level).unlocked(EFFECT)) {
            lab.receiveEnergy(25_000 - lab.getEnergyStored(), false);
            test.fail("waiting for paid research ticks");
        }
        test.assertTrue(lab.getEnergyStored() == 0, "wrong research cost after restart");
        com.mojang.logging.LogUtils.getLogger().info("M3_LAB_RESTART_VERIFIED ticks=600 cost=15000000");
    }
}
