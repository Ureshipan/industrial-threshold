package dev.industrialthreshold.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.industrialthreshold.worldgen.LevelZeroGenerator;
import net.minecraft.resources.RegistryOps;
import com.mojang.serialization.JsonOps;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.worldgen.RoomPalette;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class PaletteTests {
    @GameTest(template = "bench")
    public static void validateGeneratorWeights(GameTestHelper test) {
        var ops = RegistryOps.create(JsonOps.INSTANCE, test.getLevel().registryAccess());
        var codec = LevelZeroGenerator.TYPE.codec();
        var config = JsonParser.parseString("""
                {"settings":{"biome":"minecraft:the_void","layers":[],"structure_overrides":[]}}
                """).getAsJsonObject();
        test.assertTrue(codec.parse(ops,config).result().isPresent(), "legacy generator settings rejected");
        for (String invalid : new String[]{"{}", "{\"office\":-1}", "{\"unknown\":1}", "{\"office\":0}"}) {
            config.add("room_weights", JsonParser.parseString(invalid));
            test.assertTrue(codec.parse(ops,config).error().isPresent(), "accepted invalid weights " + invalid);
        }
        config.add("room_weights", JsonParser.parseString("{\"partition\":1}"));
        var generator = codec.parse(ops,config).getOrThrow();
        var encoded = codec.encodeStart(ops,generator).getOrThrow().getAsJsonObject();
        test.assertTrue(encoded.getAsJsonObject("room_weights").get("partition").getAsInt() == 1,
                "custom weights discarded");
        test.succeed();
    }

    @GameTest(template = "bench")
    public static void validateRoomMaterials(GameTestHelper test) {
        JsonObject palette = RoomPalette.CODEC.encodeStart(JsonOps.INSTANCE, RoomPalette.DEFAULT)
                .getOrThrow().getAsJsonObject();
        palette.addProperty("floor", "minecraft:green_wool");
        test.assertTrue(RoomPalette.CODEC.parse(JsonOps.INSTANCE,palette).getOrThrow().floor() == Blocks.GREEN_WOOL,
                "custom floor was discarded");
        for (String invalid : new String[]{"minecraft:air","minecraft:sand","minecraft:chest","industrial_threshold:unknown"}) {
            palette.addProperty("floor",invalid);
            test.assertTrue(RoomPalette.CODEC.parse(JsonOps.INSTANCE,palette).error().isPresent(), "accepted " + invalid);
        }
        test.succeed();
    }
}
