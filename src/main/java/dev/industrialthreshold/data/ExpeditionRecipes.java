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
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.STRAINER.get())
                .pattern("IBI").pattern("CGC").define('I',Items.IRON_INGOT).define('B',Items.IRON_BARS)
                .define('C',Items.COPPER_INGOT).define('G',Items.GLASS_BOTTLE)
                .unlockedBy("has_bottle",has(Items.GLASS_BOTTLE)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.BUS.get(), 2)
                .pattern("III").pattern("CPC").define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT)
                .define('P', IndustrialThreshold.PORT.get()).unlockedBy("has_port", has(IndustrialThreshold.PORT.get())).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.COIL.get(), 2)
                .pattern("CIC").pattern("CRC").pattern("CIC").define('I', Items.IRON_INGOT)
                .define('C', Items.COPPER_INGOT).define('R', Items.REDSTONE).unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.CROWN.get(), 2)
                .pattern(" A ").pattern("CRC").pattern(" I ").define('A', Items.AMETHYST_SHARD)
                .define('C', Items.COPPER_INGOT).define('R', Items.LIGHTNING_ROD).define('I', Items.IRON_INGOT)
                .unlockedBy("has_amethyst", has(Items.AMETHYST_SHARD)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.RELAY.get())
                .pattern(" L ").pattern("CPC").pattern("IRI").define('L', Items.LIGHTNING_ROD)
                .define('C', Items.COPPER_INGOT).define('P', IndustrialThreshold.PORT.get())
                .define('I', Items.IRON_INGOT).define('R', Items.REPEATER)
                .unlockedBy("has_port", has(IndustrialThreshold.PORT.get())).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.DRILL.get())
                .pattern("IAI").pattern("GPG").pattern(" D ").define('I', Items.IRON_BLOCK)
                .define('A', IndustrialThreshold.PHASE_CRYSTAL.get()).define('G', Items.COPPER_BLOCK)
                .define('P', IndustrialThreshold.PORT.get()).define('D', Items.DIAMOND_PICKAXE)
                .unlockedBy("has_port", has(IndustrialThreshold.PORT.get())).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.SUPPRESSOR.get())
                .pattern("CAC").pattern("ARA").pattern("III")
                .define('C', Items.COPPER_BLOCK).define('A', IndustrialThreshold.PHASE_CRYSTAL.get())
                .define('R', Items.REPEATER).define('I', Items.IRON_INGOT)
                .unlockedBy("has_phase_crystal", has(IndustrialThreshold.PHASE_CRYSTAL.get())).save(output);
        net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.TOOLS, IndustrialThreshold.JOURNAL.get())
                .requires(Items.BOOK).requires(Items.COPPER_INGOT)
                .unlockedBy("has_book", has(Items.BOOK)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.PORT.get(), 2)
                .pattern("ICI").pattern("CRC")
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT).define('R', Items.REDSTONE)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.SAMPLE_BENCH.get())
                .pattern("GGG").pattern("I I").define('G', Items.GLASS_PANE).define('I', Items.IRON_INGOT)
                .unlockedBy("has_glass", has(Items.GLASS_PANE)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.LAB.get())
                .pattern("GAG").pattern("CRC").pattern("III")
                .define('G', Items.GLASS).define('A', Items.AMETHYST_SHARD).define('C', Items.COPPER_INGOT)
                .define('R', Items.COMPARATOR).define('I', Items.IRON_INGOT)
                .unlockedBy("has_comparator", has(Items.COMPARATOR)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, IndustrialThreshold.SCANNER.get())
                .pattern(" CA").pattern("IGI").pattern("IRI")
                .define('C', Items.COPPER_INGOT).define('A', Items.AMETHYST_SHARD)
                .define('I', Items.IRON_INGOT).define('G', Items.GLASS_PANE).define('R', Items.REDSTONE)
                .unlockedBy("has_amethyst", has(Items.AMETHYST_SHARD)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.THRESHOLD.get())
                .pattern("OAO").pattern("CEC").pattern("OIO")
                .define('O', Items.OBSIDIAN).define('A', Items.AMETHYST_BLOCK)
                .define('C', Items.COPPER_BLOCK).define('E', Items.ENDER_PEARL).define('I', Items.IRON_BLOCK)
                .unlockedBy("has_ender_pearl", has(Items.ENDER_PEARL)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.GATEWAY.get(), 2)
                .pattern("ICI").pattern("AEA").pattern("ICI")
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_BLOCK)
                .define('A', Items.AMETHYST_SHARD).define('E', Items.ENDER_PEARL)
                .unlockedBy("has_ender_pearl", has(Items.ENDER_PEARL)).save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, IndustrialThreshold.ANCHOR.get())
                .pattern(" A ").pattern("CRC").pattern("III")
                .define('A', Items.AMETHYST_BLOCK).define('C', Items.COPPER_INGOT)
                .define('R', Items.REDSTONE_BLOCK).define('I', Items.IRON_INGOT)
                .unlockedBy("has_amethyst_block", has(Items.AMETHYST_BLOCK)).save(output);
    }
}
