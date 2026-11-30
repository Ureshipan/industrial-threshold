package dev.industrialthreshold.worldgen;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class OfficeDriftTests {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench")
    public static void officeDriftPreservesConstruction(GameTestHelper test) {
        var office = test.getLevel().getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        var corner = new BlockPos(1600,65,1600);
        var fake = corner.above(12);
        office.setBlockAndUpdate(fake, IndustrialThreshold.CABINET.get().defaultBlockState());
        test.assertFalse(OfficeDrift.shift(office, fake), "shifted a cabinet outside generated furniture");
        office.removeBlock(fake,false);
        for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) {
            var pos = corner.offset(x,0,z);
            var original = office.getBlockState(pos);
            if (!original.is(IndustrialThreshold.WALLPAPER.get()) || !OfficeDrift.shift(office,pos)) continue;
            var changed = office.getBlockState(pos);
            test.assertTrue(changed != original && changed == office.getBlockState(pos.above(3)), "partition partly shifted");
            test.assertTrue(StructureProtection.protectedAt(office,pos), "shift removed generated protection");
            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var neighbour = pos.relative(side);
                if (!office.isEmptyBlock(neighbour)) continue;
                office.setBlockAndUpdate(neighbour, Blocks.BARREL.defaultBlockState());
                test.assertFalse(OfficeDrift.shift(office,pos), "shifted a partition against a player container");
                office.removeBlock(neighbour,false);
                break;
            }
            for (int y = 0; y < 4; y++) office.setBlockAndUpdate(pos.above(y),original);
            com.mojang.logging.LogUtils.getLogger().info("OFFICE_DRIFT_PROTECTION_VERIFIED");
            test.succeed();
            return;
        }
        test.fail("expected a natural free partition end");
    }
}
