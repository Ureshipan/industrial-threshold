package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.machine.AnchorEntity;
import dev.industrialthreshold.machine.GatewayEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@PrefixGameTestTemplate(false)
public final class GatewayRestartTest {
    // These positions are outside the resettable GameTest structure in each disposable world.
    private static final BlockPos HOME = new BlockPos(264, 192, 264);
    private static final BlockPos REMOTE = new BlockPos(392, 92, 392);
    private static final UUID OWNER = UUID.fromString("7e274474-95a2-4c3a-ba67-f2dd94145cb9");
    private static final UUID LINK = UUID.fromString("028024bd-105a-41c5-9517-f423ad64bea8");

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 2600)
    public static void gatewayRestart(GameTestHelper test) {
        var home = test.getLevel();
        var remote = home.getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        boolean prepare = "prepare".equals(System.getProperty("industrial_threshold.gatewayRestart"));
        ScannerRestartTest.verify(test, remote, prepare);
        // GameTestRunner clears Overworld forced tickets after every completed batch.
        // The harness supplies loaded endpoints on both boots, like an external chunk loader.
        home.setChunkForced(16, 16, true);
        remote.setChunkForced(24, 24, true);
        if (prepare) {
            test.assertTrue(home.isEmptyBlock(HOME) && remote.isEmptyBlock(REMOTE), "fixture occupied");
            home.setBlockAndUpdate(HOME, IndustrialThreshold.GATEWAY.get().defaultBlockState());
            remote.setBlockAndUpdate(REMOTE, IndustrialThreshold.GATEWAY.get().defaultBlockState());
        }

        var sender = (GatewayEntity) home.getBlockEntity(HOME);
        var receiver = (GatewayEntity) remote.getBlockEntity(REMOTE);
        test.assertTrue(sender != null && receiver != null, "gateway missing after boot");
        if (prepare) {
            SuppressorChecks.prepareLocked(test, remote);
            var data = new CompoundTag();
            data.putUUID("Owner", OWNER);
            data.putUUID("Link", LINK);
            data.putLong("Peer", REMOTE.asLong());
            sender.loadCustomOnly(data, home.registryAccess());
            data.putLong("Peer", HOME.asLong());
            data.putLong("Stored", 19_999_999L);
            receiver.loadCustomOnly(data, remote.registryAccess());
            sender.receiveEnergy(1000, false);
            test.startSequence().thenWaitUntil(() -> test.assertTrue(
                    sender.getEnergyStored() == 998 && receiver.getEnergyStored() == 20_000_000, "fixture not settled"))
                    .thenWaitUntil(() -> LaboratoryRestartTest.paused(test))
                    .thenExecute(() -> SuppressorChecks.locked(test, remote))
                    .thenExecute(() -> LogUtils.getLogger().info("M2_RESTART_READY"))
                    .thenSucceed();
            return;
        }

        test.assertTrue(sender.getEnergyStored() == 998 && receiver.getEnergyStored() == 20_000_000,
                "on-disk gateway balances changed");
        for (var gateway : new GatewayEntity[] {sender, receiver}) {
            var data = gateway.saveWithoutMetadata(home.registryAccess());
            test.assertTrue(OWNER.equals(data.getUUID("Owner")) && LINK.equals(data.getUUID("Link")),
                    "lost gateway identity");
        }
        var portalPos = HOME.above(2).south(4); // Keep the arch clear of the saved laboratory inventory.
        home.setBlockAndUpdate(portalPos, IndustrialThreshold.THRESHOLD.get().defaultBlockState());
        ThresholdTests.frame(home,portalPos);
        var portal = (dev.industrialthreshold.machine.ThresholdEntity) home.getBlockEntity(portalPos);
        var prepaid = new CompoundTag();
        prepaid.putLong("Stored", 3_753_750L);
        portal.loadCustomOnly(prepaid, home.registryAccess());
        var inspector = test.makeMockServerPlayerInLevel();
        try {
            inspector.setPos(portalPos.getX() + .5, portalPos.getY(), portalPos.getZ() - 1);
            inspector.setShiftKeyDown(true);
            var hit = new net.minecraft.world.phys.BlockHitResult(portalPos.getCenter(), net.minecraft.core.Direction.NORTH, portalPos, false);
            inspector.gameMode.useItemOn(inspector, home, inspector.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            var menu = (dev.industrialthreshold.machine.PowerMenu) inspector.containerMenu;
            test.assertTrue(menu.get(dev.industrialthreshold.machine.PowerMenu.Meter.OPENING_COST) == 3_750_000
                    && menu.get(dev.industrialthreshold.machine.PowerMenu.Meter.HOLDING_COST) == 3750,
                    "server menu reported the wrong energy profile");
        } finally {
            home.getServer().getPlayerList().remove(inspector);
        }
        test.assertTrue(portal.open() && portal.getEnergyStored() == 3750, "scaled opening debit incorrect");
        var combat = new WatcherCombat(test, remote);
        // Drain the saved remote charge using the normal rate-limited extraction port.
        test.startSequence().thenWaitUntil(() -> test.assertTrue(portal.getEnergyStored() == 0
                && portal.state() == dev.industrialthreshold.machine.ThresholdController.State.OPEN, "scaled holding cost incorrect"))
                .thenWaitUntil(() -> {
            receiver.extractEnergy(Integer.MAX_VALUE, false);
            test.assertTrue(receiver.getEnergyStored() == 0 && sender.getEnergyStored() == 0,
                    "draining buffers: home=" + sender.getEnergyStored() + " remote=" + receiver.getEnergyStored());
        }).thenExecute(() -> {
            remote.setBlockAndUpdate(REMOTE.east(), IndustrialThreshold.ANCHOR.get().defaultBlockState());
            home.setBlockAndUpdate(HOME.west(), IndustrialThreshold.SOURCE.get().defaultBlockState());
        }).thenWaitUntil(() -> test.assertTrue(anchor(test).controller().paid() == 1172, "power did not resume"))
          .thenExecute(() -> home.setBlockAndUpdate(HOME.west(), Blocks.AIR.defaultBlockState()))
          .thenWaitUntil(() -> test.assertTrue(anchor(test).controller().paid() == 0
                  && sender.getEnergyStored() == 0 && receiver.getEnergyStored() == 0, "blackout incomplete"))
          .thenExecute(() -> home.setBlockAndUpdate(HOME.west(), IndustrialThreshold.SOURCE.get().defaultBlockState()))
          .thenWaitUntil(() -> test.assertTrue(anchor(test).controller().paid() == 1172, "anchor failed to restart"))
          .thenWaitUntil(() -> LaboratoryRestartTest.finish(test))
          .thenExecute(() -> LaboratoryRestartTest.nextAnalysis(test, 0))
          .thenWaitUntil(() -> LaboratoryRestartTest.payScaled(test, "recurrence_record"))
          .thenExecute(() -> LaboratoryRestartTest.nextAnalysis(test, 1))
          .thenWaitUntil(() -> LaboratoryRestartTest.payScaled(test, "phase_suppressor"))
          .thenExecute(() -> LogUtils.getLogger().info("M3_LAB_SUPPRESSOR_UNLOCKED scaled_price=9375"))
          .thenExecute(combat::prepare)
          .thenExecute(() -> SuppressorChecks.startUnlocked(test, remote))
          .thenWaitUntil(() -> SuppressorChecks.waitForField(test, remote))
          .thenExecute(() -> SuppressorChecks.field(test, remote, combat))
          .thenWaitUntil(() -> SuppressorChecks.exhausted(test, remote))
          .thenWaitUntil(() -> SuppressorChecks.waitForField(test, remote))
          .thenExecute(() -> SuppressorChecks.remove(test, remote, combat))
          .thenExecute(() -> {
              remote.setChunkForced(24, 24, false);
              LogUtils.getLogger().info("M2_RESTART_RECOVERED profile=RTG scale=1.5 gate=0.5 open=3750000 hold=3750 anchor=1172");
          })
          .thenSucceed();
    }

    private static AnchorEntity anchor(GameTestHelper test) {
        var remote = test.getLevel().getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        return (AnchorEntity) remote.getBlockEntity(REMOTE.east());
    }
}
