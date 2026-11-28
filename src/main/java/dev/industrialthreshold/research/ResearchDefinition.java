package dev.industrialthreshold.research;

import java.util.Map;
import java.util.Set;

public record ResearchDefinition(String id, Set<String> prerequisites,
        long energyPerTick, int durationTicks, Map<String, Integer> samples,
        String unlock, int warehouseAnchors, int signatures) {
    public ResearchDefinition(String id, Set<String> prerequisites, long energyPerTick, int durationTicks,
            Map<String,Integer> samples,String unlock,int warehouseAnchors) {
        this(id,prerequisites,energyPerTick,durationTicks,samples,unlock,warehouseAnchors,0);
    }
    public ResearchDefinition(String id, Set<String> prerequisites, long energyPerTick, int durationTicks,
            Map<String, Integer> samples, String unlock) {
        this(id, prerequisites, energyPerTick, durationTicks, samples, unlock, 0);
    }

    public ResearchDefinition {
        java.util.Objects.requireNonNull(id);
        java.util.Objects.requireNonNull(unlock);
        prerequisites = Set.copyOf(prerequisites);
        samples = Map.copyOf(samples);
        if (warehouseAnchors < 0 || energyPerTick <= 0 || durationTicks <= 0 || samples.values().stream().anyMatch(count -> count <= 0)) {
            throw new IllegalArgumentException("Invalid research costs for " + id);
        }
    }
}
