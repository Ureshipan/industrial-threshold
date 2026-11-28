package dev.industrialthreshold.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;

/** Stored world settings for deep-sector generation and field equipment. */
public record DeepProfile(List<Integer> weights, List<Landmark> landmarks, SoundEvent ambience,
                          double equipmentFactor, int encounterInterval) {
    public enum Landmark implements StringRepresentable {
        PIPEWORK, SWITCHBOARD, BASIN_LIGHT, COTTAGE, GANTRY, INSTRUMENT_RACK;
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    private static final Codec<List<Integer>> WEIGHTS = Codec.intRange(0,1000).listOf().validate(values ->
            values.size() == 5 && values.stream().anyMatch(weight -> weight>0) ? DataResult.success(values)
                    : DataResult.error(() -> "Expected five sector weights with a positive total"));
    public static final Codec<DeepProfile> CODEC = RecordCodecBuilder.create(i -> i.group(
            WEIGHTS.fieldOf("variant_weights").forGetter(DeepProfile::weights),
            StringRepresentable.fromEnum(Landmark::values).listOf().fieldOf("landmarks").forGetter(DeepProfile::landmarks),
            BuiltInRegistries.SOUND_EVENT.byNameCodec().fieldOf("ambience").forGetter(DeepProfile::ambience),
            Codec.doubleRange(.25,2).fieldOf("equipment_factor").forGetter(DeepProfile::equipmentFactor),
            Codec.intRange(0,24000).fieldOf("encounter_interval").forGetter(DeepProfile::encounterInterval)
    ).apply(i,DeepProfile::new));

    int variant(RandomSource random) {
        int total = 0;
        for (int weight : weights) total += weight;
        int choice = random.nextInt(total);
        for (int index = 0; index < weights.size(); index++) {
            choice -= weights.get(index);
            if (choice < 0) return index;
        }
        throw new IllegalStateException("Invalid sector weights");
    }
}
