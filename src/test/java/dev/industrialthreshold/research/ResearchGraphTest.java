package dev.industrialthreshold.research;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResearchGraphTest {
    private final String signal = "industrial_threshold:signal";
    private final String phase = "industrial_threshold:phase";

    private ResearchDefinition definition(String id, String... requirements) {
        return new ResearchDefinition(id, Set.of(requirements), 100, 20, Map.of(signal, 1), phase);
    }

    @Test void acceptsReverseInputOrder() {
        assertEquals(2, ResearchGraph.validate(List.of(definition(phase, signal), definition(signal))).size());
    }

    @Test void rejectsInvalidDependencies() {
        assertThrows(IllegalArgumentException.class, () -> ResearchGraph.validate(List.of(definition(phase, signal))));
        assertThrows(IllegalArgumentException.class, () -> ResearchGraph.validate(List.of(definition(phase, signal), definition(signal, phase))));
        assertThrows(IllegalArgumentException.class, () -> ResearchGraph.validate(List.of(definition(signal), definition(signal))));
    }
}
