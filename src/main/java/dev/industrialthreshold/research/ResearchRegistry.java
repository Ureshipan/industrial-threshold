package dev.industrialthreshold.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.industrialthreshold.core.IndustrialThreshold;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

public final class ResearchRegistry {
    public static final ResourceKey<Registry<ResearchDefinition>> KEY = ResourceKey.createRegistryKey(
            ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "research"));
    private static final Codec<String> ID = ResourceLocation.CODEC.xmap(ResourceLocation::toString, ResourceLocation::parse);
    private static final Codec<ResearchDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ID.fieldOf("id").forGetter(ResearchDefinition::id),
            ID.listOf().xmap(Set::copyOf, List::copyOf).fieldOf("prerequisites").forGetter(ResearchDefinition::prerequisites),
            Codec.LONG.fieldOf("energy_per_tick").forGetter(ResearchDefinition::energyPerTick),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("duration_ticks").forGetter(ResearchDefinition::durationTicks),
            Codec.unboundedMap(ID, Codec.intRange(1, Integer.MAX_VALUE)).fieldOf("samples").forGetter(ResearchDefinition::samples),
            ID.fieldOf("unlock").forGetter(ResearchDefinition::unlock),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("warehouse_anchors", 0).forGetter(ResearchDefinition::warehouseAnchors),
            Codec.intRange(0,4).optionalFieldOf("field_signatures",0).forGetter(ResearchDefinition::signatures)
    ).apply(instance, ResearchDefinition::new));

    private ResearchRegistry() {}

    public static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(KEY, CODEC);
    }

    public static void validate(AddReloadListenerEvent event) {
        var definitions = new ArrayList<ResearchDefinition>();
        for (var entry : event.getRegistryAccess().registryOrThrow(KEY).entrySet()) {
            var definition = entry.getValue();
            if (!entry.getKey().location().toString().equals(definition.id())) {
                throw new IllegalArgumentException("Research ID " + definition.id() + " differs from " + entry.getKey().location());
            }
            definitions.add(definition);
        }
        ResearchGraph.validate(definitions);
    }
}
