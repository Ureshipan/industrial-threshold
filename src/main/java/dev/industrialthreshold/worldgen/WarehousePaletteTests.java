package dev.industrialthreshold.worldgen;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class WarehousePaletteTests {
    @GameTest(template = "bench")
    public static void legacyGeneratorAndInvalidPalette(GameTestHelper test) throws java.io.IOException {
        var level = test.getLevel();
        var resource = ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "dimension/level_1.json");
        try (var reader = level.getServer().getResourceManager().getResourceOrThrow(resource).openAsReader()) {
            var generator = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("generator");
            var palette = generator.remove("palette").getAsJsonObject();
            var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            var codec = WarehouseGenerator.TYPE.codec();
            var old = codec.parse(ops, generator).getOrThrow();
            var random = level.getChunkSource().randomState();
            var column = old.getBaseColumn(4, 4, level, random);
            test.assertTrue(column.getBlock(64).is(Blocks.SMOOTH_STONE) && column.getBlock(74).is(Blocks.SEA_LANTERN),
                    "legacy generator lost original floor or lighting");
            generator.add("palette", palette);
            palette.addProperty("floor", "minecraft:air");
            test.assertTrue(codec.parse(ops, generator).error().isPresent(), "invalid floor silently replaced");
            palette.addProperty("floor", "industrial_threshold:missing_floor");
            test.assertTrue(codec.parse(ops, generator).error().isPresent(), "unknown material silently replaced");
        }
        test.succeed();
    }
}
