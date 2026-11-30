package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.machine.AnchorController;
import dev.industrialthreshold.machine.AnchorEntity;
import dev.industrialthreshold.machine.GatewayEntity;
import dev.industrialthreshold.machine.ThresholdController;
import dev.industrialthreshold.machine.ThresholdEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@PrefixGameTestTemplate(false)
public final class SqLoadTest {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 2600)
    public static void rtgExpeditionLoad(GameTestHelper test) {
        var home = test.getLevel();
        var remote = home.getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        var generator = new BlockPos(1, 2, 1);
        // The upper RTG face serves the Threshold before its horizontal gateway port.
        var gatePos = generator.above();
        var senderPos = generator.east();
        test.setBlock(gatePos, IndustrialThreshold.THRESHOLD.get());
        ThresholdTests.frame(home,test.absolutePos(gatePos));
        test.setBlock(senderPos, IndustrialThreshold.GATEWAY.get());
        SqTests.installRtg(test, generator, "plutonium_capsule_sqc");
        var portal = (ThresholdEntity) home.getBlockEntity(test.absolutePos(gatePos));
        var sender = (GatewayEntity) home.getBlockEntity(test.absolutePos(senderPos));
        var far = new BlockPos(392, 92, 392);
        remote.setChunkForced(24, 24, true);
        remote.setBlockAndUpdate(far, IndustrialThreshold.GATEWAY.get().defaultBlockState());
        var receiver = (GatewayEntity) remote.getBlockEntity(far);
        var tag = new CompoundTag();
        tag.putUUID("Owner", UUID.randomUUID());
        tag.putUUID("Link", UUID.randomUUID());
        tag.putLong("Peer", far.asLong());
        sender.loadCustomOnly(tag, home.registryAccess());
        tag.putLong("Peer", sender.getBlockPos().asLong());
        receiver.loadCustomOnly(tag, remote.registryAccess());
        var anchors = new AnchorEntity[3];
        var positions = java.util.List.of(far.east(), far.west(), far.south());
        for (int i = 0; i < anchors.length; i++) {
            remote.setBlockAndUpdate(positions.get(i), IndustrialThreshold.ANCHOR.get().defaultBlockState());
            anchors[i] = (AnchorEntity) remote.getBlockEntity(positions.get(i));
        }

        class Measurement {
            net.minecraft.server.level.ServerPlayer explorer;
            int chargeTicks;
            long incoming;
            int samples;

            void open() {
                chargeTicks = (int) test.getTick();
                int before = portal.getEnergyStored();
                explorer = SurvivalPlayers.join(test);
                var pos = portal.getBlockPos();
                explorer.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
                var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), net.minecraft.core.Direction.SOUTH, pos, false);
                Runnable use = () -> explorer.gameMode.useItemOn(explorer, home, explorer.getMainHandItem(),
                        net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                use.run();
                test.assertTrue(portal.state() == ThresholdController.State.OPEN
                        && before - portal.getEnergyStored() == 5_000_000, "RTG opening cost");
                ThresholdTests.cross(explorer,pos);
                test.assertTrue(explorer.level() == remote && ThresholdTravel.hasOpenLink(explorer), "powered entry failed");
                explorer.hasChangedDimension();
            }

            void returnHome() {
                try {
                    home.getServer().getCommands().performPrefixedCommand(explorer.createCommandSourceStack(), "industrial_threshold return");
                    test.assertTrue(explorer.level() == home && explorer.blockPosition().closerThan(portal.getBlockPos(), 6), "powered return failed");
                    LogUtils.getLogger().info("SQ_SURVIVAL_ROUNDTRIP chargeTicks={} cost=5000000", chargeTicks);
                } finally {
                    home.getServer().getPlayerList().remove(explorer);
                }
            }

            void prepareLoad() {
                // Start steady-state sampling with charged buffers, isolating steady load from the sequential filling of buffers.
                // The earlier cold start above was powered solely by the installed RTG.
                var portalTag = portal.saveWithoutMetadata(home.registryAccess());
                portalTag.putLong("Stored", ThresholdController.CAPACITY);
                portal.loadCustomOnly(portalTag, home.registryAccess());
                for (var anchor : anchors) {
                    var anchorTag = anchor.saveWithoutMetadata(remote.registryAccess());
                    anchorTag.putLong("Stored", AnchorController.CAPACITY);
                    anchor.loadCustomOnly(anchorTag, remote.registryAccess());
                }
            }

            void sample() {
                test.assertTrue(portal.state() == ThresholdController.State.OPEN, "Threshold closed");
                for (var anchor : anchors) {
                    test.assertTrue(anchor.controller().paid() == 782, "underpowered anchor");
                    incoming += anchor.inputLastTick();
                }
                samples++;
            }

            void verify() {
                test.assertTrue(samples == 1200 && incoming == 3L * 782 * samples, "remote input did not cover demand: " + incoming);
                test.assertTrue(portal.getEnergyStored() >= ThresholdController.CAPACITY - 5000, "Threshold reserve falling");
                remote.setChunkForced(24, 24, false);
                LogUtils.getLogger().info("SQ_EXPEDITION_OK seed={} chargeTicks={} samples={} holding=5000 anchors=3 anchorInput={} deliveredBuffer={}",
                        home.getSeed(), chargeTicks, samples, incoming, receiver.getEnergyStored());
            }
        }
        var measurement = new Measurement();
        test.startSequence().thenWaitUntil(() -> test.assertTrue(portal.state() == ThresholdController.State.READY, "charging from RTG"))
                .thenExecute(measurement::open).thenIdle(40).thenExecute(measurement::returnHome)
                .thenExecute(measurement::prepareLoad).thenIdle(40).thenExecuteFor(1200, measurement::sample)
                .thenExecute(measurement::verify).thenSucceed();
    }
}
