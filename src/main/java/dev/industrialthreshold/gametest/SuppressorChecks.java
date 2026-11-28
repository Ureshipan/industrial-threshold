package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.SuppressorEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;

final class SuppressorChecks {
    private static final BlockPos POS = new BlockPos(399, 94, 392);

    private static CraftingInput ingredients(GameTestHelper test, boolean unlocked) {
        var slots = new java.util.ArrayList<>(List.of(Items.COPPER_BLOCK, Items.AIR, Items.COPPER_BLOCK,
                Items.AIR, Items.REPEATER, Items.AIR, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT)
                .stream().map(ItemStack::new).toList());
        for (int slot : new int[]{1, 3, 5}) {
            var output = LaboratoryRestartTest.calibrate(test);
            test.assertTrue(output.is(unlocked ? IndustrialThreshold.PHASE_CRYSTAL.get() : Items.AMETHYST_SHARD),
                    "wrong calibration result");
            slots.set(slot, output);
        }
        return CraftingInput.of(3, 3, slots);
    }

    static void prepareLocked(GameTestHelper test, ServerLevel level) {
        test.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, ingredients(test, false), level).isEmpty(), "crafted before research");
        level.setBlockAndUpdate(POS, IndustrialThreshold.SUPPRESSOR.get().defaultBlockState());
        level.setBlockAndUpdate(POS.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        var port = level.getCapability(Capabilities.EnergyStorage.BLOCK, POS, Direction.WEST);
        test.assertTrue(port != null && port.receiveEnergy(100000, false) == 100000, "suppressor port");
    }

    static void locked(GameTestHelper test, ServerLevel level) {
        var device = (SuppressorEntity)level.getBlockEntity(POS);
        test.assertTrue(device.getEnergyStored() == 100000 && !SuppressorEntity.covers(level, POS.getCenter()), "locked device operated");
        level.removeBlock(POS.above(), false);
    }

    static void startUnlocked(GameTestHelper test, ServerLevel level) {
        var input = ingredients(test, true);
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var result = recipe.value().assemble(input, level.registryAccess());
        test.assertTrue(result.is(IndustrialThreshold.SUPPRESSOR.asItem()), "research did not allow crafting");
        var device = (SuppressorEntity)level.getBlockEntity(POS);
        test.assertTrue(device.getEnergyStored() == 100000, "lost offline charge");
        level.setBlockAndUpdate(POS.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
    }

    static void waitForField(GameTestHelper test, ServerLevel level) {
        test.assertTrue(SuppressorEntity.covers(level, POS.getCenter().add(8,0,0)), "waiting for paid field across chunk boundary");
    }

    static void field(GameTestHelper test, ServerLevel level, WatcherCombat combat) {
        var device = (SuppressorEntity)level.getBlockEntity(POS);
        int stored = device.getEnergyStored();
        test.assertTrue(SuppressorEntity.covers(level, POS.getCenter()) && device.getEnergyStored() == stored, "duplicate payment");
        test.assertTrue(!SuppressorEntity.covers(level, POS.getCenter().add(8.01,0,0)), "field exceeded radius");
        combat.vulnerable();
        level.removeBlock(POS.above(), false);
        combat.immune();
        test.assertTrue(!SuppressorEntity.covers(level, POS.getCenter()), "field survived redstone cutoff");
        level.setBlockAndUpdate(POS.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
    }

    static void exhausted(GameTestHelper test, ServerLevel level) {
        var device = (SuppressorEntity)level.getBlockEntity(POS);
        test.assertTrue(device.getEnergyStored() == 25000 && !SuppressorEntity.covers(level, POS.getCenter()), "waiting for blackout");
        var port = level.getCapability(Capabilities.EnergyStorage.BLOCK, POS, Direction.EAST);
        test.assertTrue(port.receiveEnergy(12500,true) == 12500 && device.getEnergyStored() == 25000, "simulation charged buffer");
        port.receiveEnergy(12500,false);
    }

    static void remove(GameTestHelper test, ServerLevel level, WatcherCombat combat) {
        test.assertTrue(SuppressorEntity.covers(level, POS.getCenter()), "field did not resume");
        combat.finish();
        level.removeBlock(POS, false);
        test.assertTrue(!SuppressorEntity.covers(level, POS.getCenter()), "removed field still active");
        level.removeBlock(POS.above(), false);
        com.mojang.logging.LogUtils.getLogger().info("M3_SUPPRESSOR_VERIFIED radius=8 price=37500");
    }
}
