package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class LevelZeroTests {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench")
    public static void negativeSectorSeam(GameTestHelper test) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "level_0"));
        var level = test.getLevel().getServer().getLevel(key);
        test.assertTrue(level != null, "Level 0 missing");
        int open = 0;
        for (int z = -64; z < 0; z++) {
            var west = new BlockPos(-65,65,z);
            var east = west.east();
            boolean doorway = level.getBlockState(west).isAir();
            test.assertTrue(doorway == level.getBlockState(east).isAir(), "asymmetric seam at " + west);
            test.assertTrue(level.getBlockState(east.below()).is(Blocks.BROWN_TERRACOTTA), "missing floor");
            test.assertTrue(level.getBlockState(west.above(5)).is(Blocks.BEDROCK), "missing shell");
            if (doorway) open++;
        }
        test.assertTrue(open == 2, "expected one two-block doorway, got " + open);
        com.mojang.logging.LogUtils.getLogger().info("M1_SEAM_VERIFIED");
        test.succeed();
    }
}
