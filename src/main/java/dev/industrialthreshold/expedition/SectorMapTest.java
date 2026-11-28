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
    public static void scanAssignmentChecksTheBayInsideTheBorder(GameTestHelper test) {
        var border = new net.minecraft.world.level.border.WorldBorder();
        long target = ChunkPos.asLong(-2, -2);
        border.setCenter(-95.5, -95.5);
        border.setSize(24);
        test.assertTrue(WarehouseSurvey.targetFits(border, target, false), "sector center outside test border");
        test.assertTrue(!WarehouseSurvey.targetFits(border, target, true), "scanner assigned an inaccessible bay");
        border.setCenter(-118.5, -119.5);
        test.assertTrue(WarehouseSurvey.targetFits(border, target, true), "accessible scanner bay was rejected");
        test.succeed();
    }

    @GameTest(template = "bench")
    public static void refreshesObservedDirectionAndBoundsDoorHistory(GameTestHelper test) {
        var archive = new CompoundTag();
        var door = new net.minecraft.core.BlockPos(-28, 65, 36);
        for (int i = 0; i < 16; i++) {
            var from = door.east(i * 16);
            DoorObservations.record(archive, from, from.north(), false, i);
        }
        DoorObservations.record(archive, door, door.south(), false, 80);
        DoorObservations.record(archive, door, door.west(), true, 100);
        var entries = archive.getList("DoorObservations", net.minecraft.nbt.Tag.TAG_COMPOUND);
        test.assertTrue(entries.size() == 16 && entries.getCompound(0).getLong("Door") == door.east(32).asLong(),
                "door history evicted the wrong entry");
        var refreshed = entries.getCompound(14);
        test.assertTrue(refreshed.getLong("Door") == door.asLong() && refreshed.getLong("Landing") == door.south().asLong()
                && refreshed.getLong("Tick") == 80 && !refreshed.getBoolean("FromWarehouse"), "stale forward observation");
        test.assertTrue(entries.getCompound(15).getBoolean("FromWarehouse"), "return crossing overwrote the forward route");
        test.succeed();
    }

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
