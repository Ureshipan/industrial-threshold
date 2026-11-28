package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.research.ResearchRegistry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class ResearchTests {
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
