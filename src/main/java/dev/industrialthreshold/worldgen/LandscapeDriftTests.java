package dev.industrialthreshold.worldgen;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.DeepSurvey;
import dev.industrialthreshold.expedition.OriginOperation;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.expedition.WarehouseSurvey;
import dev.industrialthreshold.gametest.SurvivalPlayers;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class LandscapeDriftTests {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 6000)
    public static void landscapeChunkReloads(GameTestHelper test) {
        var player = SurvivalPlayers.join(test);
        var sequence = test.startSequence();
        for (var key : List.of(ThresholdTravel.LEVEL_ONE, DeepSurvey.PIPES.dimension, DeepSurvey.STATION.dimension,
                DeepSurvey.POOLS.dimension, DeepSurvey.HILLS.dimension, OriginOperation.ORIGIN)) {
            var level = test.getLevel().getServer().getLevel(key);
            var area = testArea(level);
            var pos = area.getMiddleBlockPosition(80);
            LevelChunk[] first = {null};
            boolean[] unloaded = {false};
            Consumer<ChunkEvent.Unload> listener = event -> {
                if (event.getChunk() == first[0]) unloaded[0] = true;
            };
            sequence.thenExecute(() -> {
                move(player,level,pos);
                first[0] = level.getChunkAt(pos);
                NeoForge.EVENT_BUS.addListener(ChunkEvent.Unload.class,listener);
            }).thenWaitUntil(() -> test.assertTrue(first[0].getData(StructureProtection.UNSTABLE_VISIT),"waiting for visit "+key))
              .thenExecute(() -> {
                  test.assertTrue(first[0].getData(StructureProtection.OFFICE_LAYOUT)==0,"first generation changed "+key);
                  move(player,level,pos.east(800));
              }).thenWaitUntil(() -> test.assertTrue(unloaded[0],"waiting for unload "+key))
              .thenExecuteAfter(25,() -> {
                  NeoForge.EVENT_BUS.unregister(listener);
                  move(player,level,pos.east(16));
              }).thenWaitUntil(() -> {
                  var chunk = level.getChunkSource().getChunkNow(area.x,area.z);
                  test.assertTrue(chunk != null && chunk != first[0] && chunk.getData(StructureProtection.OFFICE_LAYOUT)>0,
                          "waiting for regenerated chunk "+key);
              }).thenExecute(() -> verify(test,level,level.getChunkAt(pos)));
        }
        sequence.thenExecute(() -> {
            player.server.getPlayerList().remove(player);
            com.mojang.logging.LogUtils.getLogger().info("LANDSCAPE_RELOADS_VERIFIED");
        }).thenSucceed();
    }

    private static void move(ServerPlayer player, ServerLevel level, BlockPos pos) {
        player.teleportTo(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        player.hasChangedDimension();
        level.getChunkSource().move(player);
    }

    private static ChunkPos testArea(ServerLevel level) {
        var source = level.getChunkSource();
        for (int x=-91; x<0; x++) {
            var area = new ChunkPos(x,100);
            if (source.getGenerator() instanceof DeepGenerator deep && deep.reserved(source.randomState(),area)) continue;
            if (!WarehouseSurvey.scanChunk(area)) return area;
        }
        throw new AssertionError("No eligible chunk in "+level.dimension());
    }

    private static void verify(GameTestHelper test, ServerLevel level, LevelChunk chunk) {
        var area = chunk.getPos();
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var base = generator instanceof WarehouseGenerator warehouse ? warehouse.terrain(source.randomState(),area)
                : ((DeepGenerator)generator).terrain(source.randomState(),area);
        int variant = chunk.getData(StructureProtection.OFFICE_LAYOUT);
        int changes = 0;
        for (int x=0; x<16; x++) for (int z=0; z<16; z++) for (int y=56; y<=92; y++) {
            var pos = new BlockPos(area.getMinBlockX()+x,y,area.getMinBlockZ()+z);
            var state = chunk.getBlockState(pos);
            test.assertTrue(state == LandscapeDrift.state(generator,base,variant,pos.getX(),y,pos.getZ()),"incomplete layout");
            if (state == base.state(pos.getX(),y,pos.getZ())) continue;
            test.assertTrue(x>=2 && x<=13 && z>=2 && z<=13,"broken seam");
            if (!state.isAir()) test.assertTrue(StructureProtection.protectedAt(level,pos),"unprotected landscape");
            changes++;
        }
        test.assertTrue(changes>0,"empty variant");
        var roof = area.getMiddleBlockPosition(140);
        level.setBlockAndUpdate(roof,Blocks.COBBLESTONE.defaultBlockState());
        test.assertFalse(OfficeDrift.regenerate(level,chunk),"ignored building");
        level.removeBlock(roof,false);
        com.mojang.logging.LogUtils.getLogger().info("Landscape reload {} changed {} blocks",level.dimension().location(),changes);
    }
}
