package dev.industrialthreshold.data;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import java.util.concurrent.CompletableFuture;

public final class ExpeditionRecipes extends RecipeProvider {
    private ExpeditionRecipes(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    public static void gather(GatherDataEvent event) {
        var generator = event.getGenerator();
        generator.addProvider(event.includeServer(), new ExpeditionRecipes(generator.getPackOutput(), event.getLookupProvider()));
    }

    @Override protected void buildRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, IndustrialThreshold.SCANNER.get())
                .pattern(" CA").pattern("IGI").pattern("IRI")
                .define('C', Items.COPPER_INGOT).define('A', Items.AMETHYST_SHARD)
                .define('I', Items.IRON_INGOT).define('G', Items.GLASS_PANE).define('R', Items.REDSTONE)
                .unlockedBy("has_amethyst", has(Items.AMETHYST_SHARD)).save(output);
    }
}
