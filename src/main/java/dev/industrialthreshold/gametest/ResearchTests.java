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
        var input = CraftingInput.of(3, 3, slots.stream().map(ItemStack::new).toList());
        var level = test.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var result = recipe.value().assemble(input, level.registryAccess());
        test.assertTrue(result.is(IndustrialThreshold.SCANNER.get()) && result.getCount() == 1, "wrong scanner recipe output");
        test.succeed();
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
