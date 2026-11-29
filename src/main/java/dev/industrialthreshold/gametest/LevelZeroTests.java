package dev.industrialthreshold.gametest;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import dev.industrialthreshold.machine.GatewayEntity;
import net.minecraft.nbt.CompoundTag;
import dev.industrialthreshold.machine.ThresholdEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.reality.StabilityService;
import com.mojang.logging.LogUtils;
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
    private static void useBlock(ServerPlayer player, BlockPos pos) {
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static void structureMining(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var player = test.makeMockServerPlayerInLevel();
        try {
            for (var key : java.util.List.of(ThresholdTravel.LEVEL_ZERO, ThresholdTravel.LEVEL_ONE)) {
                var level = server.getLevel(key);
                var wall = new BlockPos(0, 66, 0);
                while (level.isEmptyBlock(wall) && wall.getZ() < 64) wall = wall.south();
                var floor = wall.atY(64);
                player.teleportTo(level, wall.getX()+.5, 66, wall.getZ()+1.5, 0, 0);
                test.assertFalse(player.gameMode.destroyBlock(wall), "player broke generated wall");
                test.assertFalse(player.gameMode.destroyBlock(floor), "player broke generated floor");
                var build = wall.above(14);
                level.setBlockAndUpdate(build.below(), Blocks.STONE.defaultBlockState());
                player.teleportTo(level, build.getX()+2.5, build.getY(), build.getZ()+.5, 0, 0);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.COBBLESTONE));
                useBlock(player, build.below());
                test.assertTrue(level.getBlockState(build).is(Blocks.COBBLESTONE), "player placement failed");
                test.assertTrue(player.gameMode.destroyBlock(build), "player could not remove their block");
                level.removeBlock(build.below(), false);
            }
        } finally {
            server.getPlayerList().remove(player);
        }
        LogUtils.getLogger().info("STRUCTURE_MINING_VERIFIED");
    }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 1000)
    public static void gatewayAcrossDimensions(GameTestHelper test) {
        var home = test.getLevel();
        var remote = home.getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        var localPos = test.absolutePos(new BlockPos(1, 1, 1));
        var remotePos = new BlockPos(1032, 92, 1032);
        test.assertTrue(remote.isEmptyBlock(remotePos), "remote test site occupied");
        test.assertTrue(remote.setChunkForced(64, 64, true), "test chunk was already forced");
        home.setBlockAndUpdate(localPos, IndustrialThreshold.GATEWAY.get().defaultBlockState());
        remote.setBlockAndUpdate(remotePos, IndustrialThreshold.GATEWAY.get().defaultBlockState());
        var sender = (GatewayEntity) home.getBlockEntity(localPos);
        var receiver = (GatewayEntity) remote.getBlockEntity(remotePos);
        var owner = test.makeMockServerPlayerInLevel();
        var visitor = test.makeMockServerPlayerInLevel();
        try {
            owner.setPos(localPos.getX() + .5, localPos.getY(), localPos.getZ() - 1);
            visitor.setPos(owner.position());
            owner.setShiftKeyDown(true);
            visitor.setShiftKeyDown(true);
            useBlock(owner, localPos);
            useBlock(visitor, localPos);
            var binding = sender.saveWithoutMetadata(home.registryAccess());
            test.assertTrue(binding.getUUID("Owner").equals(owner.getUUID()), "another player claimed the gateway");
            var portalPos = localPos.above();
            home.setBlockAndUpdate(portalPos, IndustrialThreshold.THRESHOLD.get().defaultBlockState());
            var portal = (ThresholdEntity) home.getBlockEntity(portalPos);
            var charge = new CompoundTag();
            charge.putLong("Stored", 40_000_000L);
            portal.loadCustomOnly(charge, home.registryAccess());
            useBlock(owner, portalPos);
            var monitor = (dev.industrialthreshold.machine.PowerMenu) owner.containerMenu;
            test.assertTrue(monitor.get(dev.industrialthreshold.machine.PowerMenu.Meter.STORED) == 40_000_000
                    && portal.state() == dev.industrialthreshold.machine.ThresholdController.State.READY,
                    "inspecting charged Threshold opened it");
            owner.closeContainer();
            owner.setShiftKeyDown(false);
            visitor.setShiftKeyDown(false);
            useBlock(owner, portalPos);
            useBlock(visitor, portalPos);
            for (int y = 1; y <= 3; y++) {
                home.setBlockAndUpdate(portalPos.above(y).east(), Blocks.IRON_BLOCK.defaultBlockState());
                home.setBlockAndUpdate(portalPos.above(y).west(), Blocks.IRON_BLOCK.defaultBlockState());
            }
            home.setBlockAndUpdate(portalPos.above(3), Blocks.COPPER_BLOCK.defaultBlockState());
            useBlock(owner, portalPos);
            test.assertTrue(owner.level() == home, "assembled arch teleported before crossing");
            var frameState = home.getBlockState(portalPos);
            frameState.getBlock().stepOn(home, portalPos, frameState, owner);
            test.assertTrue(visitor.level() == remote && owner.level() == remote, "two-player powered entry failed");
            test.assertTrue(portal.getEnergyStored() == 20_000_000, "opening cost charged more than once");
            owner.setPos(remotePos.getX() + .5, remotePos.getY(), remotePos.getZ() - 1);
            owner.setShiftKeyDown(true);
            useBlock(owner, remotePos);
            owner.setShiftKeyDown(false);
            useBlock(owner, remotePos);
            monitor = (dev.industrialthreshold.machine.PowerMenu) owner.containerMenu;
            test.assertTrue(monitor.get(dev.industrialthreshold.machine.PowerMenu.Meter.STATE) == GatewayEntity.Connection.LINKED.ordinal(),
                    "remote diagnostics did not report the link");
            owner.closeContainer();
            owner.setShiftKeyDown(true);
            var paired = receiver.saveWithoutMetadata(remote.registryAccess());
            test.assertTrue(paired.hasUUID("Link") && paired.getUUID("Link").equals(binding.getUUID("Link")),
                    "receiver did not retain the owner's selected channel");
            test.assertTrue(remote.isEmptyBlock(remotePos.above()), "copy test site occupied");
            var copiedStack = new ItemStack(IndustrialThreshold.GATEWAY.get());
            paired.putLong("Stored", 42_000);
            BlockItem.setBlockEntityData(copiedStack, receiver.getType(), paired);
            owner.setItemInHand(InteractionHand.MAIN_HAND, copiedStack);
            useBlock(owner, remotePos);
            var copy = remote.getBlockEntity(remotePos.above());
            test.assertTrue(copy instanceof GatewayEntity, "copied item was not placed");
            var copiedData = copy.saveWithoutMetadata(remote.registryAccess());
            test.assertTrue(!copiedData.contains("Link") && !copiedData.contains("Peer") && copiedData.getLong("Stored") == 0,
                    "item placement duplicated an active channel or energy");
            remote.removeBlock(remotePos.above(), false);
            LogUtils.getLogger().info("M2_PAIRED_PLAYERS_VERIFIED");
        } finally {
            home.getServer().getPlayerList().remove(visitor);
            home.getServer().getPlayerList().remove(owner);
        }
        var tag = receiver.saveWithoutMetadata(remote.registryAccess());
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
                            var restored = (GatewayEntity) remote.getBlockEntity(remotePos);
                            test.assertTrue(restored != receiver && restored.getEnergyStored() == 20_000_000,
                                    "remote buffer was not restored");
                            remote.removeBlock(remotePos, false);
                            remote.setChunkForced(64, 64, false);
                            LogUtils.getLogger().info("M2_GATEWAY_VERIFIED");
                        })
                        .thenSucceed();
            });
        });
    }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 700)
    public static void poweredFieldDecay(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        var pos = new BlockPos(104, 90, 104);
        test.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.west()) && level.isEmptyBlock(pos.east()),
                "field test site is occupied");
        boolean addedTicket = level.setChunkForced(6, 6, true);
        level.setBlockAndUpdate(pos, IndustrialThreshold.ANCHOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.east(), IndustrialThreshold.ANCHOR.get().defaultBlockState());
        var labPos = pos.above();
        level.setBlockAndUpdate(labPos, IndustrialThreshold.LAB.get().defaultBlockState());
        var lab = (dev.industrialthreshold.machine.LaboratoryEntity)level.getBlockEntity(labPos);
        var operator = test.makeMockServerPlayerInLevel();
        var job = new net.minecraft.nbt.CompoundTag();
        job.putUUID("Operator", operator.getUUID());
        job.putString("Research", "industrial_threshold:field_test");
        job.putString("Unlock", "industrial_threshold:field_test");
        job.putInt("Price", 100);
        job.putInt("Total", 1000);
        job.putInt("Remaining", 1000);
        job.putInt("Stored", 100000);
        lab.loadCustomOnly(job, level.registryAccess());
        double baseline = StabilityService.at(level, pos).value();
        var anchor = (dev.industrialthreshold.machine.AnchorEntity) level.getBlockEntity(pos);
        Runnable pulse = () -> {
            int demand = anchor.controller().requiredPower();
            test.assertTrue(anchor.getEnergyStored() == 0, "previous pulse was not consumed");
            test.assertTrue(anchor.receiveEnergy(demand, false) == demand, "anchor rejected pulse");
        };
        test.startSequence().thenWaitUntil(() -> test.assertTrue(level.isPositionEntityTicking(pos)
                        && level.getGameTime() % 20 == 5, "waiting for ticking sector and field window"))
                .thenExecute(pulse).thenExecuteAfter(20, pulse).thenExecuteAfter(20, pulse)
                .thenExecuteAfter(20, () -> {
            test.assertTrue(lab.getEnergyStored() == 100000, "unstable field allowed research");
            double expected = baseline + (1 - baseline) / 20;
            double actual = StabilityService.at(level, pos).value();
            test.assertTrue(Math.abs(actual - expected) < 1e-9, "pulsed field: expected " + expected + " got " + actual);
            LogUtils.getLogger().info("M2_FIELD_PULSE base={} measured={}", baseline, actual);
            level.setBlockAndUpdate(pos.west(), IndustrialThreshold.SOURCE.get().defaultBlockState());
        }).thenExecuteAfter(225, () -> {
            var before = StabilityService.at(level, pos);
            test.assertTrue(before.value() > .35, "anchor did not raise stability above the base range");
            test.assertTrue(lab.getEnergyStored() < 100000, "stabilized laboratory did not progress");
            level.removeBlock(pos, false);
            level.removeBlock(pos.west(), false);
            test.runAfterDelay(20, () -> {
                var after = StabilityService.at(level, pos);
                test.assertTrue(Math.abs(after.value() - (before.value() - .04)) < 1e-9,
                        "removed anchor field failed to decay: " + before + " -> " + after);
                test.assertTrue(level.getBlockState(pos.east()).is(IndustrialThreshold.ANCHOR.get()), "observer removed");
                test.runAfterDelay(180, () -> {
                    test.assertTrue(!StabilityService.at(level, labPos).safe(), "field stayed safe");
                    int stopped = lab.getEnergyStored();
                    test.runAfterDelay(5, () -> {
                        test.assertTrue(lab.getEnergyStored() == stopped, "unstable laboratory charged a work tick");
                        operator.teleportTo(level, 104.5, 65, 104.5, 0, 0);
                        operator.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, IndustrialThreshold.JOURNAL.toStack());
                        test.assertTrue(new dev.industrialthreshold.expedition.JournalRecall(true).activate(operator), "journal evacuation refused");
                        test.assertTrue(operator.serverLevel() == level.getServer().overworld(), "operator evacuation failed");
                        test.runAfterDelay(2, () -> {
                            test.assertTrue(!lab.saveWithoutMetadata(level.registryAccess()).contains("Research"),
                                    "evacuation retained operator job");
                            test.assertTrue(!dev.industrialthreshold.research.DiscoveryClaims.get(level).unlocked("industrial_threshold:field_test"),
                                    "cancelled research granted an effect");
                            level.getServer().getPlayerList().remove(operator);
                            level.removeBlock(labPos, false);
                            level.removeBlock(pos.east(), false);
                            if (addedTicket) level.setChunkForced(6, 6, false);
                            LogUtils.getLogger().info("M3_LAB_FIELD_EVACUATION_VERIFIED");
                            LogUtils.getLogger().info("M2_FIELD_VERIFIED");
                            test.succeed();
                        });
                    });
                });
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
            test.assertTrue(level.getBlockState(east.below()).is(IndustrialThreshold.CARPET.get()), "missing floor");
            test.assertTrue(level.getBlockState(west.above(5)).is(Blocks.BEDROCK), "missing shell");
            if (doorway) open++;
        }
        test.assertTrue(open == 4, "expected one four-block doorway, got " + open);
        structureMining(test);
        LogUtils.getLogger().info("M1_SEAM_VERIFIED");
        test.succeed();
    }
}
