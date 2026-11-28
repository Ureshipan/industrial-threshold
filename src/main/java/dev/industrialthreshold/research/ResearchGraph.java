package dev.industrialthreshold.research;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ResearchGraph {
    private ResearchGraph() {}

    public static Map<String, ResearchDefinition> validate(Collection<ResearchDefinition> definitions) {
        var registry = new HashMap<String, ResearchDefinition>();
        var remaining = new HashMap<String, Integer>();
        var dependents = new HashMap<String, List<String>>();
        var ready = new ArrayDeque<String>();
        for (var definition : definitions) {
            var id = definition.id();
            if (registry.putIfAbsent(id, definition) != null) {
                throw new IllegalArgumentException("Duplicate research " + id);
            }
            remaining.put(id, definition.prerequisites().size());
            if (definition.prerequisites().isEmpty()) ready.add(id);
            for (var prerequisite : definition.prerequisites()) {
                dependents.computeIfAbsent(prerequisite, ignored -> new ArrayList<>()).add(id);
            }
        }
        for (var id : dependents.keySet()) {
            if (!registry.containsKey(id)) throw new IllegalArgumentException("Unknown prerequisite " + id);
        }
        while (!ready.isEmpty()) {
            var id = ready.remove();
            remaining.remove(id);
            for (var dependent : dependents.getOrDefault(id, List.of())) {
                if (remaining.merge(dependent, -1, Integer::sum) == 0) ready.add(dependent);
            }
        }
        if (!remaining.isEmpty()) throw new IllegalArgumentException("Blocked by research cycle: " + remaining.keySet());
        return Map.copyOf(registry);
    }
}
