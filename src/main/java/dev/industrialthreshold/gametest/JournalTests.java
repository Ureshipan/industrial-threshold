package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ExpeditionJournal;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class JournalTests {
    @GameTest(template = "bench")
    public static void bearingsAndPassageLocations(GameTestHelper test) {
        test.assertTrue(dev.industrialthreshold.expedition.FieldBearing.octant(0,-5,180) == 0,"north ahead");
        test.assertTrue(dev.industrialthreshold.expedition.FieldBearing.octant(-5,0,0) == 2,"west on right");
        test.assertTrue(dev.industrialthreshold.expedition.FieldBearing.octant(5,0,0) == 6,"east on left");
        test.assertTrue(dev.industrialthreshold.expedition.FieldBearing.octant(-5,0,450) == 0,"wrapped yaw");
        for (int shift : new int[]{-32,0,32}) {
            var door = new net.minecraft.core.BlockPos(shift+4,65,shift+4);
            test.assertTrue(dev.industrialthreshold.expedition.WarehouseDoor.socket(door),"local passage");
            test.assertTrue(dev.industrialthreshold.expedition.WarehouseDoor.socket(door.east(7)),"distant passage");
            test.assertFalse(dev.industrialthreshold.expedition.WarehouseDoor.socket(door.above()),"wrong floor");
        }
        test.succeed();
    }

    @GameTest(template = "bench")
    public static void personalNotesSurviveRespawn(GameTestHelper test) {
        var writer = test.makeMockServerPlayerInLevel();
        var players = writer.serverLevel().getServer().getPlayerList();
        var other = test.makeMockServerPlayerInLevel();
        try {
            var manuscript = new ItemStack(Items.WRITABLE_BOOK);
            String note = "Service corridor, sector -7";
            manuscript.set(DataComponents.WRITABLE_BOOK_CONTENT, new WritableBookContent(List.of(Filterable.passThrough(note))));
            writer.setItemInHand(InteractionHand.OFF_HAND, manuscript);
            writer.setItemInHand(InteractionHand.MAIN_HAND, IndustrialThreshold.JOURNAL.toStack());
            writer.setShiftKeyDown(true);
            writer.getMainHandItem().use(writer.level(), writer, InteractionHand.MAIN_HAND);
            test.assertTrue(ExpeditionJournal.pages(other).stream().noneMatch(p -> p.getString().contains(note)), "notes leaked");
            writer = players.respawn(writer, false, Entity.RemovalReason.KILLED);
            test.assertTrue(ExpeditionJournal.pages(writer).stream().anyMatch(p -> p.getString().equals(note)), "lost field note");
        } finally {
            players.remove(writer);
            players.remove(other);
        }
        test.succeed();
    }
}
