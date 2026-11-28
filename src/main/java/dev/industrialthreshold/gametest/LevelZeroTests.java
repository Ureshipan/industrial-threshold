package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class LevelZeroTests {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 1000)
    public static void gatewayAcrossDimensions(GameTestHelper test) {
        var home = test.getLevel();
        var remote = home.getServer().getLevel(dev.industrialthreshold.expedition.ThresholdTravel.LEVEL_ZERO);
        var localPos = test.absolutePos(new BlockPos(1, 1, 1));
        var remotePos = new BlockPos(1032, 92, 1032);
        test.assertTrue(remote.isEmptyBlock(remotePos), "remote test site occupied");
        test.assertTrue(remote.setChunkForced(64, 64, true), "test chunk was already forced");
        home.setBlockAndUpdate(localPos, IndustrialThreshold.GATEWAY.get().defaultBlockState());
        remote.setBlockAndUpdate(remotePos, IndustrialThreshold.GATEWAY.get().defaultBlockState());
        var sender = (dev.industrialthreshold.machine.GatewayEntity) home.getBlockEntity(localPos);
        var receiver = (dev.industrialthreshold.machine.GatewayEntity) remote.getBlockEntity(remotePos);
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putUUID("Owner", java.util.UUID.randomUUID());
        tag.putUUID("Link", java.util.UUID.randomUUID());
        tag.putLong("Peer", remotePos.asLong());
        sender.loadCustomOnly(tag, home.registryAccess());
        tag.putLong("Peer", localPos.asLong());
        tag.putLong("Stored", 19_999_999);
        receiver.loadCustomOnly(tag, remote.registryAccess());
        test.assertTrue(sender.receiveEnergy(1000, false) == 1000, "home rejected deposit");
        test.runAfterDelay(10, () -> {
            test.assertTrue(receiver.getEnergyStored() == 20_000_000 && sender.getEnergyStored() == 998,
                    "near-full transfer failed conservation");
            test.assertTrue(receiver.extractEnergy(900, false) == 900, "remote port rejected load");
            test.runAfterDelay(5, () -> {
                test.assertTrue(receiver.getEnergyStored() == 19_999_998 && sender.getEnergyStored() == 0,
                        "incorrect transfer after output resumed");
                remote.setChunkForced(64, 64, false);
                test.startSequence()
                        .thenWaitUntil(() -> test.assertTrue(receiver.isRemoved() && !remote.isLoaded(remotePos), "remote block entity is still loaded"))
                        .thenExecute(() -> test.assertTrue(sender.receiveEnergy(1000, false) == 1000, "deposit rejected"))
                        .thenExecuteAfter(10, () -> {
                            test.assertFalse(remote.isLoaded(remotePos), "gateway loaded the peer chunk");
                            test.assertTrue(sender.getEnergyStored() == 1000, "debit while peer unloaded");
                            remote.setChunkForced(64, 64, true);
                        })
                        .thenWaitUntil(() -> test.assertTrue(sender.getEnergyStored() == 997, "channel did not resume"))
                        .thenExecute(() -> {
                            var restored = (dev.industrialthreshold.machine.GatewayEntity) remote.getBlockEntity(remotePos);
                            test.assertTrue(restored != receiver && restored.getEnergyStored() == 20_000_000,
                                    "remote buffer was not restored");
                            remote.removeBlock(remotePos, false);
                            remote.setChunkForced(64, 64, false);
                            com.mojang.logging.LogUtils.getLogger().info("M2_GATEWAY_VERIFIED");
                        })
                        .thenSucceed();
            });
        });
    }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 180)
    public static void poweredFieldDecay(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(dev.industrialthreshold.expedition.ThresholdTravel.LEVEL_ZERO);
        var pos = new BlockPos(104, 90, 104);
        test.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.west()) && level.isEmptyBlock(pos.east()),
                "field test site is occupied");
        boolean addedTicket = level.setChunkForced(6, 6, true);
        level.setBlockAndUpdate(pos, IndustrialThreshold.ANCHOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.east(), IndustrialThreshold.ANCHOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.west(), IndustrialThreshold.SOURCE.get().defaultBlockState());
        test.runAfterDelay(65, () -> {
            var before = dev.industrialthreshold.reality.StabilityService.at(level, pos);
            test.assertTrue(before.value() > .35, "anchor did not raise stability above the base range");
            level.removeBlock(pos, false);
            level.removeBlock(pos.west(), false);
            test.runAfterDelay(20, () -> {
                var after = dev.industrialthreshold.reality.StabilityService.at(level, pos);
                test.assertTrue(Math.abs(after.value() - (before.value() - .04)) < 1e-9,
                        "removed anchor field failed to decay: " + before + " -> " + after);
                test.assertTrue(level.getBlockState(pos.east()).is(IndustrialThreshold.ANCHOR.get()), "observer removed");
                level.removeBlock(pos.east(), false);
                if (addedTicket) level.setChunkForced(6, 6, false);
                com.mojang.logging.LogUtils.getLogger().info("M2_FIELD_VERIFIED");
                test.succeed();
            });
        });
    }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench")
    public static void negativeSectorSeam(GameTestHelper test) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "level_0"));
        var level = test.getLevel().getServer().getLevel(key);
        test.assertTrue(level != null, "Level 0 missing");
        int open = 0;
        for (int z = -64; z < 0; z++) {
            var west = new BlockPos(-65,65,z);
            var east = west.east();
            boolean doorway = level.getBlockState(west).isAir();
            test.assertTrue(doorway == level.getBlockState(east).isAir(), "asymmetric seam at " + west);
            test.assertTrue(level.getBlockState(east.below()).is(Blocks.BROWN_TERRACOTTA), "missing floor");
            test.assertTrue(level.getBlockState(west.above(5)).is(Blocks.BEDROCK), "missing shell");
            if (doorway) open++;
        }
        test.assertTrue(open == 2, "expected one two-block doorway, got " + open);
        com.mojang.logging.LogUtils.getLogger().info("M1_SEAM_VERIFIED");
        test.succeed();
    }
}
