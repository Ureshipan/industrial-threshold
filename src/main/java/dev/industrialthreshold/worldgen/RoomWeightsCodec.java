package dev.industrialthreshold.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.industrialthreshold.topology.RoomWeights;
import java.util.Map;
import java.util.Set;

final class RoomWeightsCodec {
    private static final Set<String> TEMPLATES = Set.of("office", "cross_corridor", "partition", "column_hall");
    static final Codec<RoomWeights> CODEC = Codec.unboundedMap(Codec.STRING, Codec.intRange(0,Integer.MAX_VALUE))
            .comapFlatMap(RoomWeightsCodec::decode, weights -> Map.of("office",weights.office(),
                    "cross_corridor",weights.corridor(), "partition",weights.partition(), "column_hall",weights.columnHall()));

    private static DataResult<RoomWeights> decode(Map<String,Integer> entries) {
        for (String name : entries.keySet()) {
            if (!TEMPLATES.contains(name)) return DataResult.error(() -> "Unknown Level 0 room template: " + name);
        }
        try {
            return DataResult.success(new RoomWeights(entries.getOrDefault("office",0),
                    entries.getOrDefault("cross_corridor",0), entries.getOrDefault("partition",0),
                    entries.getOrDefault("column_hall",0)));
        } catch (IllegalArgumentException invalid) {
            return DataResult.error(invalid::getMessage);
        }
    }
}
