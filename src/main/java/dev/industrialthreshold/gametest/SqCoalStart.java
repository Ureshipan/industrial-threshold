package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.machine.ThresholdEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@PrefixGameTestTemplate(false)
public final class SqCoalStart {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 16000)
    public static void coalStarter(GameTestHelper test) {
        var level = test.getLevel();
        var player = SurvivalPlayers.join(test);
        var platform = new BlockPos(8, 210, 8);
        level.setChunkForced(0, 0, true);
        for (var pos : BlockPos.betweenClosed(platform.offset(-5, 0, -5), platform.offset(5, 0, 5))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        player.teleportTo(level, 8.5, 211, 5.5, 0, 0);
        var slots = List.of(Items.IRON_INGOT, Items.BLAST_FURNACE, Items.IRON_INGOT,
                Items.COPPER_INGOT, Items.REDSTONE_BLOCK, Items.COPPER_INGOT,
                Items.IRON_INGOT, Items.IRON_BLOCK, Items.IRON_INGOT);
        var input = CraftingInput.of(3, 3, slots.stream().map(ItemStack::new).toList());
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var kit = recipe.value().assemble(input, level.registryAccess());
        test.assertTrue(BuiltInRegistries.ITEM.getKey(kit.getItem()).equals(ResourceLocation.fromNamespaceAndPath("nuclearsq", "coal_generator_kit_sqc")), "wrong kit recipe");
        player.setItemInHand(InteractionHand.MAIN_HAND, kit);
        var hit = new BlockHitResult(platform.getCenter().add(0,.5,0), Direction.UP, platform, false);
        player.gameMode.useItemOn(player, level, kit, InteractionHand.MAIN_HAND, hit);
        test.assertTrue(kit.isEmpty(), "coal kit placement failed");
        var itemPorts = new java.util.ArrayList<BlockPos>();
        BlockPos output = null;
        for (var pos : BlockPos.betweenClosed(platform.offset(-3,1,-3), platform.offset(3,3,3))) {
            var id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
            if (id.equals(ResourceLocation.fromNamespaceAndPath("nuclearsq", "machine_port_energy_sqc"))) output = pos.immutable();
            if (id.equals(ResourceLocation.fromNamespaceAndPath("nuclearsq", "machine_port_item_sqc"))) itemPorts.add(pos.immutable());
        }
        test.assertTrue(output != null && itemPorts.size() == 2, "unexpected kit layout: output=" + output + " items=" + itemPorts);
        BlockPos device = Direction.Plane.HORIZONTAL.stream().map(output::relative)
                .filter(level::isEmptyBlock).findFirst().orElseThrow();
        level.setBlockAndUpdate(device, IndustrialThreshold.THRESHOLD.get().defaultBlockState());
        ThresholdTests.frame(level,device);
        var portal = (ThresholdEntity)level.getBlockEntity(device);
        test.startSequence().thenWaitUntil(() -> {
            for (var port : itemPorts) {
                var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, port, Direction.UP);
                if (handler == null) continue;
                var fuel = new ItemStack(Items.COAL, 12);
                if (ItemHandlerHelper.insertItem(handler, fuel, true).isEmpty()) {
                    test.assertTrue(ItemHandlerHelper.insertItem(handler, fuel, false).isEmpty(), "fuel insertion changed");
                    return;
                }
            }
            test.fail("waiting for assembled fuel input");
        }).thenWaitUntil(() -> test.assertTrue(portal.getEnergyStored() >= 6_000_000, "coal generator charging"))
                .thenExecute(() -> {
                    var stand = device.above();
                    player.setPos(stand.getX()+.5, stand.getY(), stand.getZ()+.5);
                    var face = new BlockHitResult(device.getCenter(), Direction.UP, device, false);
                    int before = portal.getEnergyStored();
                    player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, face);
                    ThresholdTests.cross(player,device);
                    test.assertTrue(player.level().dimension() == ThresholdTravel.LEVEL_ZERO && before - portal.getEnergyStored() == 5_000_000, "coal-powered entry failed");
                    player.hasChangedDimension();
                    LogUtils.getLogger().info("SQ_COAL_ENTRY ticks={} reserve={}", test.getTick(), portal.getEnergyStored());
                }).thenIdle(40).thenExecute(() -> {
                    level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "industrial_threshold return");
                    test.assertTrue(player.level() == level && player.blockPosition().closerThan(device, 6), "coal-powered return failed");
                    level.getServer().getPlayerList().remove(player);
                    level.setChunkForced(0, 0, false);
                    LogUtils.getLogger().info("SQ_COAL_RETURN fuel=12");
                }).thenSucceed();
    }
}
