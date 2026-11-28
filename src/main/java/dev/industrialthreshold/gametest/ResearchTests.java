package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.research.ResearchRegistry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class ResearchTests {
    @GameTest(template = "bench")
    public static void survivalScannerRecipe(GameTestHelper test) {
        var slots = java.util.List.of(Items.AIR, Items.COPPER_INGOT, Items.AMETHYST_SHARD,
                Items.IRON_INGOT, Items.GLASS_PANE, Items.IRON_INGOT,
                Items.IRON_INGOT, Items.REDSTONE, Items.IRON_INGOT);
        assertCraft(test, slots, IndustrialThreshold.SCANNER.get(), 1);
        test.succeed();
    }

    @GameTest(template = "bench")
    public static void survivalExpeditionMachines(GameTestHelper test) {
        assertCraft(test, java.util.List.of(Items.IRON_INGOT, Items.COPPER_INGOT, Items.IRON_INGOT,
                Items.COPPER_INGOT, Items.REDSTONE, Items.COPPER_INGOT,
                Items.AIR, Items.AIR, Items.AIR), IndustrialThreshold.PORT.asItem(), 2);
        assertCraft(test, java.util.List.of(Items.GLASS, Items.AMETHYST_SHARD, Items.GLASS,
                Items.COPPER_INGOT, Items.COMPARATOR, Items.COPPER_INGOT,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT), IndustrialThreshold.LAB.asItem(), 1);
        assertCraft(test, java.util.List.of(Items.OBSIDIAN, Items.AMETHYST_BLOCK, Items.OBSIDIAN,
                Items.COPPER_BLOCK, Items.ENDER_PEARL, Items.COPPER_BLOCK,
                Items.OBSIDIAN, Items.IRON_BLOCK, Items.OBSIDIAN), IndustrialThreshold.THRESHOLD.asItem(), 1);
        assertCraft(test, java.util.List.of(Items.IRON_INGOT, Items.COPPER_BLOCK, Items.IRON_INGOT,
                Items.AMETHYST_SHARD, Items.ENDER_PEARL, Items.AMETHYST_SHARD,
                Items.IRON_INGOT, Items.COPPER_BLOCK, Items.IRON_INGOT), IndustrialThreshold.GATEWAY.asItem(), 2);
        assertCraft(test, java.util.List.of(Items.AIR, Items.AMETHYST_BLOCK, Items.AIR,
                Items.COPPER_INGOT, Items.REDSTONE_BLOCK, Items.COPPER_INGOT,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT), IndustrialThreshold.ANCHOR.asItem(), 1);
        test.succeed();
    }

    @GameTest(template = "bench")
    public static void expeditionMachinesDropOneEmptyMachine(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
        var tool = new ItemStack(Items.IRON_PICKAXE);
        for (var machine : java.util.List.of(IndustrialThreshold.THRESHOLD.get(), IndustrialThreshold.GATEWAY.get(),
                IndustrialThreshold.PORT.get(), IndustrialThreshold.ANCHOR.get(), IndustrialThreshold.LAB.get(), IndustrialThreshold.SUPPRESSOR.get())) {
            var state = machine.defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            var input = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, pos, net.minecraft.core.Direction.UP);
            if (input != null && input.canReceive()) input.receiveEnergy(500, false);
            var drops = net.minecraft.world.level.block.Block.getDrops(state, level, pos, level.getBlockEntity(pos), null, tool);
            test.assertTrue(state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE), "missing pickaxe tag for " + machine);
            test.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == 1
                    && ItemStack.isSameItemSameComponents(drops.getFirst(), new ItemStack(machine)), "unexpected machine drop " + machine);
        }
        test.succeed();
    }

    private static void assertCraft(GameTestHelper test, java.util.List<net.minecraft.world.item.Item> slots,
            net.minecraft.world.item.Item expected, int amount) {
        var input = CraftingInput.of(3, 3, slots.stream().map(ItemStack::new).toList());
        var level = test.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var result = recipe.value().assemble(input, level.registryAccess());
        test.assertTrue(result.is(expected) && result.getCount() == amount, "wrong crafting result for " + expected);
    }

    @GameTest(template = "bench")
    public static void suppressorRequiresThreeDiscoveries(GameTestHelper test) {
        var registry = test.getLevel().registryAccess().registryOrThrow(ResearchRegistry.KEY);
        String[] steps = {"signal_analysis", "recurrence_analysis", "phase_analysis"};
        String[] samples = {"signal", "recurring_room", "phase_trace"};
        String previous = null;
        for (int i = 0; i < steps.length; i++) {
            var id = ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, steps[i]);
            var analysis = registry.get(id);
            test.assertTrue(analysis != null, "missing " + id);
            test.assertTrue(analysis.prerequisites().equals(previous == null ? java.util.Set.of() : java.util.Set.of(previous)), "incorrect prerequisites for " + id);
            test.assertTrue(analysis.samples().equals(java.util.Map.of(IndustrialThreshold.ID + ":" + samples[i], 1)), "incorrect sample for " + id);
            previous = analysis.id();
        }
        test.assertTrue(registry.get(ResourceLocation.parse(previous)).unlock().equals("industrial_threshold:phase_suppressor"), "missing suppressor unlock");
        test.succeed();
    }
}
