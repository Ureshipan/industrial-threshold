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
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 180)
    public static void poweredFieldDecay(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(dev.industrialthreshold.expedition.ThresholdTravel.LEVEL_ZERO);
        var pos = new BlockPos(104, 90, 104);
        test.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.west()) && level.isEmptyBlock(pos.east()),
                "field test site is occupied");
        boolean addedTicket = level.setChunkForced(6, 6, true);
        level.setBlockAndUpdate(pos, IndustrialThreshold.ANCHOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.east(), IndustrialThreshold.ANCHOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.west(), IndustrialThreshold.SOURCE.get().defaultBlockState());
        test.runAfterDelay(65, () -> {
            var before = dev.industrialthreshold.reality.StabilityService.at(level, pos);
            test.assertTrue(before.value() > .35, "anchor did not raise stability above the base range");
            level.removeBlock(pos, false);
            level.removeBlock(pos.west(), false);
            test.runAfterDelay(20, () -> {
                var after = dev.industrialthreshold.reality.StabilityService.at(level, pos);
                test.assertTrue(Math.abs(after.value() - (before.value() - .04)) < 1e-9,
                        "removed anchor field failed to decay: " + before + " -> " + after);
                test.assertTrue(level.getBlockState(pos.east()).is(IndustrialThreshold.ANCHOR.get()), "observer removed");
                level.removeBlock(pos.east(), false);
                if (addedTicket) level.setChunkForced(6, 6, false);
                com.mojang.logging.LogUtils.getLogger().info("M2_FIELD_VERIFIED");
                test.succeed();
            });
        });
    }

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
