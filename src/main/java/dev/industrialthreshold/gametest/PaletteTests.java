package dev.industrialthreshold.gametest;

import com.google.gson.JsonObject;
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
