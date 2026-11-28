package dev.industrialthreshold.expedition;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import java.util.Arrays;
import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class SectorMapTest {
    @GameTest(template = "bench")
    public static void importsLegacyOfficeRouteAndSeparatesFloors(GameTestHelper test) {
        var archive = new CompoundTag();
        var route = new ListTag();
        var old = new CompoundTag();
        old.putLong("Sector", ChunkPos.asLong(-2, 0));
        route.add(old);
        archive.put("Route", route);
        long here = ChunkPos.asLong(-1, 0);
        SectorMap.record(archive, false, here);
        SectorMap.record(archive, true, here);
        test.assertTrue(Arrays.equals(new long[]{old.getLong("Sector"), here}, archive.getLongArray("OfficeMap")), "legacy office map");
        test.assertTrue(Arrays.equals(new long[]{here}, archive.getLongArray("WarehouseMap")), "warehouse map");
        test.succeed();
    }

    @GameTest(template = "bench")
    public static void recentReturnSurvivesEviction(GameTestHelper test) {
        var archive = new CompoundTag();
        for (int i = 0; i < 256; i++) SectorMap.record(archive, false, i);
        SectorMap.record(archive, false, 0);
        SectorMap.record(archive, false, 256);
        var known = archive.getLongArray("OfficeMap");
        test.assertTrue(known.length == 256 && known[0] == 2 && known[254] == 0 && known[255] == 256, "map eviction order");
        test.succeed();
    }
}
