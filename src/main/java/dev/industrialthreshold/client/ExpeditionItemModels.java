package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ExpeditionItemModels {
    @SubscribeEvent
    public static void gather(GatherDataEvent event) {
        var generator = event.getGenerator();
        generator.addProvider(event.includeClient(), new ItemModelProvider(generator.getPackOutput(), IndustrialThreshold.ID, event.getExistingFileHelper()) {
            @Override protected void registerModels() {
                basicItem(IndustrialThreshold.JOURNAL.get());
                basicItem(IndustrialThreshold.SCANNER.get());
                basicItem(IndustrialThreshold.PHASE_CRYSTAL.get());
                basicItem(IndustrialThreshold.SAMPLE.get());
            }
        });
    }
}
