package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.BenchEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class BenchTests {
    @GameTest(template = "bench")
    public static void creativeCatalogMatchesItemRegistry(GameTestHelper test) {
        var level = test.getLevel();
        var registries = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var tab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "expedition"));
        tab.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(
                level.enabledFeatures(), false, level.registryAccess()));
        var expected = registries.stream().filter(item -> registries.getKey(item).getNamespace().equals(IndustrialThreshold.ID)).toList();
        var actual = tab.getDisplayItems().stream().map(net.minecraft.world.item.ItemStack::getItem).toList();
        test.assertTrue(actual.size() == expected.size() && actual.containsAll(expected), "creative catalog differs from item registry");
        test.assertTrue(tab.getIconItem().is(IndustrialThreshold.SCANNER.get()), "missing scanner tab icon");
        test.succeed();
    }

    @GameTest(template = "bench")
    public static void verticalPortLineStopsAndDrains(GameTestHelper h) {
        var world = h.getLevel();
        var base = h.absolutePos(new BlockPos(1, 0, 1));
        var upward = IndustrialThreshold.PORT.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.UP);
        world.setBlockAndUpdate(base, upward);
        world.setBlockAndUpdate(base.above(), upward);
        world.setBlockAndUpdate(base.above(2), upward);
        var first = world.getCapability(Capabilities.EnergyStorage.BLOCK, base, Direction.DOWN);
        var middle = world.getCapability(Capabilities.EnergyStorage.BLOCK, base.above(), Direction.DOWN);
        var last = world.getCapability(Capabilities.EnergyStorage.BLOCK, base.above(2), Direction.DOWN);
        int[] supplied = {0};
        h.startSequence().thenExecuteFor(10, () -> supplied[0] += first.receiveEnergy(100000, false))
                .thenExecute(() -> {
                    h.assertTrue(supplied[0] == 300000 && first.getEnergyStored() == 100000
                            && middle.getEnergyStored() == 100000 && last.getEnergyStored() == 100000,
                            "blocked line accepted more energy than its three buffers");
                    world.setBlockAndUpdate(base.above(3), IndustrialThreshold.SINK.get().defaultBlockState());
                }).thenWaitUntil(() -> {
                    var sink = (BenchEntity) world.getBlockEntity(base.above(3));
                    h.assertTrue(sink.stored() == supplied[0] && first.getEnergyStored() == 0
                            && middle.getEnergyStored() == 0 && last.getEnergyStored() == 0,
                            "line did not drain the exact input into the new consumer");
                }).thenSucceed();
    }

    @GameTest(template = "bench")
    public static void directionalPortBuffersOnlyAcceptedEnergy(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        var facing = Direction.EAST;
        level.setBlockAndUpdate(pos, IndustrialThreshold.PORT.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, facing));
        for (var face : Direction.values()) {
            var capability = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
            h.assertTrue((capability != null) == (face == facing.getOpposite()), "unexpected port on " + face);
        }
        var input = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, facing.getOpposite());
        h.assertTrue(input.receiveEnergy(Integer.MAX_VALUE, true) == 100000 && input.getEnergyStored() == 0, "simulated receipt changed port");
        h.assertTrue(input.receiveEnergy(-5, false) == 0 && input.receiveEnergy(80000, false) == 80000
                && input.receiveEnergy(80000, false) == 20000, "input rate or capacity bypassed");
        var port = level.getBlockEntity(pos);
        port.loadCustomOnly(port.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        h.runAfterDelay(3, () -> {
            h.assertTrue(input.getEnergyStored() == 100000, "disconnected port lost energy");
            level.setBlockAndUpdate(pos.east(), IndustrialThreshold.SINK.get().defaultBlockState());
            var sink = (BenchEntity) level.getBlockEntity(pos.east());
            var limits = new net.minecraft.nbt.CompoundTag();
            limits.putInt("Limit", 7000);
            sink.loadCustomOnly(limits, level.registryAccess());
            h.runAfterDelay(3, () -> {
                h.assertTrue(sink.stored() > 0 && sink.stored() <= 28000 && input.getEnergyStored() + sink.stored() == 100000,
                        "port lost or duplicated a partial transfer");
                h.succeed();
            });
        });
    }

    @GameTest(template = "bench")
    public static void anchorMenuControls(GameTestHelper h) {
        var relative = new BlockPos(1, 1, 1);
        h.setBlock(relative, IndustrialThreshold.ANCHOR.get());
        var pos = h.absolutePos(relative);
        var anchor = (dev.industrialthreshold.machine.AnchorEntity) h.getLevel().getBlockEntity(pos);
        var player = h.makeMockServerPlayerInLevel();
        player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() - 1);
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false);
        player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        var menu = (dev.industrialthreshold.machine.AnchorMenu) player.containerMenu;
        anchor.receiveEnergy(100_000, false);
        h.assertTrue(menu.clickMenuButton(player, 3) && anchor.controller().radius() == 64, "radius preset rejected");
        h.assertTrue(!menu.clickMenuButton(player, 4), "invalid preset accepted");
        player.setPos(pos.getX() + 30, pos.getY(), pos.getZ());
        h.assertTrue(!menu.clickMenuButton(player, 0) && anchor.controller().radius() == 64, "remote configuration succeeded");
        h.getLevel().getServer().getPlayerList().remove(player);
        h.runAfterDelay(1, () -> {
            h.assertTrue(anchor.controller().paid() == 50_000, "configured radius was not charged");
            var snapshot = anchor.saveWithoutMetadata(h.getLevel().registryAccess());
            anchor.loadCustomOnly(snapshot, h.getLevel().registryAccess());
            h.assertTrue(anchor.controller().radius() == 64 && anchor.controller().paid() == 0, "reloaded preset incorrect");
            h.succeed();
        });
    }

    @GameTest(template = "bench")
    public static void reloadLegacyAnchorBuffer(GameTestHelper h) {
        var pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, IndustrialThreshold.ANCHOR.get());
        var anchor = (dev.industrialthreshold.machine.AnchorEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        var lookup = h.getLevel().registryAccess();
        var legacy = new net.minecraft.nbt.CompoundTag();
        legacy.putInt("Stored", 9_000_071);
        anchor.loadCustomOnly(legacy, lookup);
        var saved = anchor.saveWithoutMetadata(lookup);
        h.assertTrue(saved.contains("Stored", net.minecraft.nbt.Tag.TAG_LONG), "expected a 64-bit balance");
        h.assertTrue(saved.getLong("Stored") == 9_000_071L, "legacy balance changed during migration");
        h.succeed();
    }

    @GameTest(template = "bench")
    public static void adjacentSourcePaysAnchorLoad(GameTestHelper h) {
        var source = new BlockPos(0, 1, 0);
        var anchorPos = source.east();
        h.setBlock(anchorPos, IndustrialThreshold.ANCHOR.get());
        h.setBlock(source, IndustrialThreshold.SOURCE.get());
        var anchor = (dev.industrialthreshold.machine.AnchorEntity)
                h.getLevel().getBlockEntity(h.absolutePos(anchorPos));
        h.runAfterDelay(5, () -> {
            h.assertTrue(anchor.controller().paid() == 3125, "adjacent source did not power anchor");
            h.setBlock(source, Blocks.AIR);
            int before = anchor.getEnergyStored();
            h.runAfterDelay(2, () -> {
                h.assertTrue(before - anchor.getEnergyStored() == 6250, "incorrect disconnected load");
                h.succeed();
            });
        });
    }

    @GameTest(template = "bench")
    public static void sharedFacesAndLongCapacity(GameTestHelper h) {
        var pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, IndustrialThreshold.SINK.get());
        var level = h.getLevel();
        var absolute = h.absolutePos(pos);
        var sink = (BenchEntity) level.getBlockEntity(absolute);
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putLong("Stored", Long.MAX_VALUE - 9);
        tag.putInt("Limit", 7);
        sink.loadCustomOnly(tag, level.registryAccess());
        var north = level.getCapability(Capabilities.EnergyStorage.BLOCK, absolute, Direction.NORTH);
        var south = level.getCapability(Capabilities.EnergyStorage.BLOCK, absolute, Direction.SOUTH);
        h.assertTrue(north.receiveEnergy(6, false) == 6 && south.receiveEnergy(6, true) == 1, "shared faces");
        sink.loadCustomOnly(sink.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        h.assertTrue(south.receiveEnergy(6, false) == 1 && north.receiveEnergy(1, false) == 0, "reloaded budget");
        h.runAfterDelay(1, () -> {
            h.assertTrue(north.receiveEnergy(7, false) == 2 && sink.stored() == Long.MAX_VALUE, "long capacity");
            h.assertTrue(north.receiveEnergy(1, true) == 0 && north.getEnergyStored() == Integer.MAX_VALUE, "saturation");
            h.succeed();
        });
    }

    @GameTest(template = "bench")
    public static void adjacentTransferAndRemoval(GameTestHelper h) {
        var source = new BlockPos(0, 1, 0);
        var sink = source.east();
        h.setBlock(sink, IndustrialThreshold.SINK.get());
        var cache = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, h.getLevel(),
                h.absolutePos(sink), Direction.WEST);
        var port = cache.getCapability();
        h.assertTrue(port instanceof BenchEntity && port.canReceive(), "missing FE receiver");
        h.assertTrue(port.receiveEnergy(Integer.MAX_VALUE, true) == BenchEntity.DEFAULT_LIMIT, "simulation");
        h.assertTrue(port.getEnergyStored() == 0 && !port.canExtract(), "sink generated energy");
        h.setBlock(source, IndustrialThreshold.SOURCE.get());
        h.runAfterDelay(5, () -> {
            var receiver = (BenchEntity) port;
            long before = receiver.stored();
            h.assertTrue(before > 0, "no committed FE");
            h.runAfterDelay(5, () -> {
                h.assertTrue(receiver.stored() - before == 5L * BenchEntity.DEFAULT_LIMIT, "incorrect tick budget");
                h.setBlock(source, Blocks.AIR);
                long disconnected = receiver.stored();
                h.runAfterDelay(4, () -> {
                    h.assertTrue(receiver.stored() == disconnected, "flow after disconnect");
                    h.setBlock(sink, Blocks.AIR);
                    h.assertTrue(cache.getCapability() == null, "cached receiver survived removal");
                    h.succeed();
                });
            });
        });
    }
}
