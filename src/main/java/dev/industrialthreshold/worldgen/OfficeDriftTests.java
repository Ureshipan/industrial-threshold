package dev.industrialthreshold.worldgen;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.gametest.SurvivalPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class OfficeDriftTests {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 1000)
    public static void officeDriftPreservesConstruction(GameTestHelper test) {
        var office = test.getLevel().getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        var source = office.getChunkSource();
        var generator = (LevelZeroGenerator)source.getGenerator();
        var player = SurvivalPlayers.join(test);
        var area = new ChunkPos(-100,100);
        while (!generator.mayReplan(generator.room(source.randomState(),area,0),area)
                || generator.room(source.randomState(),area,0).bay.kind() != dev.industrialthreshold.topology.RoomTemplate.COLUMN_HALL)
        {
            test.assertTrue(area.x<156,"fixture needs a non-landmark column hall");
            area = new ChunkPos(area.x+1,area.z);
        }
        final var target = area;
        var pos = target.getMiddleBlockPosition(65);
        player.teleportTo(office,pos.getX()+.5,65,pos.getZ()+.5,0,0);
        player.hasChangedDimension();
        source.move(player);
        var first = office.getChunkAt(pos);
        boolean[] unloaded = {false};
        java.util.function.Consumer<net.neoforged.neoforge.event.level.ChunkEvent.Unload> listener =
                event -> { if (event.getChunk() == first) unloaded[0] = true; };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.ChunkEvent.Unload.class, listener);
        test.startSequence().thenWaitUntil(() -> test.assertTrue(first.getData(StructureProtection.UNSTABLE_VISIT), "waiting for unstable visit"))
            .thenExecute(() -> {
                test.assertTrue(first.getData(StructureProtection.OFFICE_LAYOUT)==0,"first visit regenerated");
                player.teleportTo(office,pos.getX()+800.5,65,pos.getZ()+.5,0,0);
                source.move(player);
                test.assertTrue(first.getData(StructureProtection.OFFICE_LAYOUT)==0,"departure regenerated");
            }).thenWaitUntil(() -> test.assertTrue(unloaded[0],"waiting for actual unload"))
            .thenExecuteAfter(30, () -> {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);
                player.teleportTo(office,pos.getX()+16.5,65,pos.getZ()+.5,0,0);
                source.move(player);
            })
            .thenWaitUntil(() -> {
                var loaded = source.getChunkNow(target.x,target.z);
                test.assertTrue(loaded != null && loaded != first && loaded.getData(StructureProtection.OFFICE_LAYOUT)!=0,
                        "reload failed: different="+(loaded!=null && loaded!=first)+" entitiesReady="+office.areEntitiesLoaded(target.toLong()));
            }).thenExecute(() -> {
                var chunk = office.getChunkAt(pos);
                var old = generator.room(source.randomState(),target,0);
                var next = generator.room(source.randomState(),target,chunk.getData(StructureProtection.OFFICE_LAYOUT));
                int changed = 0;
                for (int x=0; x<16; x++) for (int z=0; z<16; z++) for (int y=63; y<=70; y++) {
                    var at = new BlockPos(target.getMinBlockX()+x,y,target.getMinBlockZ()+z);
                    var actual = chunk.getBlockState(at);
                    test.assertTrue(actual == next.state(at.getX(),y,at.getZ()), "incomplete new layout");
                    if (actual != old.state(at.getX(),y,at.getZ())) {
                        changed++;
                        test.assertTrue(x>=2 && x<=13 && z>=2 && z<=13 && y>=65 && y<=68,"changed seam");
                        if (!actual.isAir()) test.assertTrue(StructureProtection.protectedAt(office,at),"new wall can be mined");
                    }
                }
                test.assertTrue(changed>0 && changed%4==0,"unchanged or incomplete partition");
                int variant = chunk.getData(StructureProtection.OFFICE_LAYOUT);
                OfficeDrift.watch(new net.neoforged.neoforge.event.level.ChunkWatchEvent.Watch(player,chunk,office));
                test.assertTrue(variant==chunk.getData(StructureProtection.OFFICE_LAYOUT),"second watch regenerated a loaded room");
                var item = new net.minecraft.world.entity.item.ItemEntity(office,pos.getX()+.5,65,pos.getZ()+.5,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
                office.addFreshEntity(item);
                test.assertFalse(OfficeDrift.regenerate(office,chunk),"ignored dropped cargo");
                test.assertFalse(item.isRemoved(),"lost dropped cargo");
                item.discard();
                var roof = pos.atY(138);
                office.setBlockAndUpdate(roof,Blocks.COBBLESTONE.defaultBlockState());
                test.assertFalse(OfficeDrift.regenerate(office,chunk),"ignored construction above the ceiling");
                office.removeBlock(roof,false);
                var anchor = pos.east(12);
                office.setBlockAndUpdate(anchor,IndustrialThreshold.ANCHOR.get().defaultBlockState());
                test.assertFalse(OfficeDrift.regenerate(office,chunk),"ignored neighbouring anchor");
                office.removeBlock(anchor,false);
                office.getServer().getPlayerList().remove(player);
                com.mojang.logging.LogUtils.getLogger().info("OFFICE_DRIFT_PROTECTION_VERIFIED changed={}",changed);
            }).thenSucceed();
    }
}
