package dev.industrialthreshold.data;

import dev.industrialthreshold.core.IndustrialThreshold;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.neoforge.data.event.GatherDataEvent;

public final class MachineLoot extends BlockLootSubProvider {
    private MachineLoot(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    public static void gather(GatherDataEvent event) {
        var generator = event.getGenerator();
        var blocks = new LootTableProvider.SubProviderEntry(MachineLoot::new, LootContextParamSets.BLOCK);
        generator.addProvider(event.includeServer(), new LootTableProvider(generator.getPackOutput(),
                Set.of(), List.of(blocks), event.getLookupProvider()));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return List.of(IndustrialThreshold.STRAINER.get(), IndustrialThreshold.BUS.get(), IndustrialThreshold.COIL.get(), IndustrialThreshold.CROWN.get(), IndustrialThreshold.RELAY.get(), IndustrialThreshold.DRILL.get(), IndustrialThreshold.THRESHOLD.get(), IndustrialThreshold.GATEWAY.get(),
                IndustrialThreshold.SAMPLE_BENCH.get(), IndustrialThreshold.PORT.get(), IndustrialThreshold.ANCHOR.get(), IndustrialThreshold.LAB.get(), IndustrialThreshold.SUPPRESSOR.get());
    }

    @Override
    protected void generate() {
        getKnownBlocks().forEach(this::dropSelf);
    }
}
