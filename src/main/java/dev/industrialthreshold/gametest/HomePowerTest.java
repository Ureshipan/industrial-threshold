package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.machine.BenchEntity;
import dev.industrialthreshold.machine.ThresholdEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class HomePowerTest {
    @GameTest(templateNamespace=IndustrialThreshold.ID, template="bench", timeoutTicks=850)
    public static void homePowerDuringExpedition(GameTestHelper test) throws Exception {
        var home = test.getLevel().getServer().overworld();
        var player = SurvivalPlayers.join(test);
        var gatePos = new BlockPos(256007,170,256007);
        var plant = gatePos.east(320).atY(171);
        var sink = plant.east(9); // Adjacent chunk inside the marked power site.
        home.getChunkAt(plant);
        home.getChunkAt(sink);
        home.setBlockAndUpdate(sink.west(),IndustrialThreshold.SOURCE.get().defaultBlockState());
        home.setBlockAndUpdate(sink,IndustrialThreshold.SINK.get().defaultBlockState());
        home.setBlockAndUpdate(plant,net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState());
        player.teleportTo(home,plant.getX()+.5,171,plant.getZ()+1.5,0,0);
        player.setItemInHand(InteractionHand.MAIN_HAND,IndustrialThreshold.JOURNAL.toStack());
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.COMPASS));
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player,home,player.getMainHandItem(),InteractionHand.MAIN_HAND,
                new BlockHitResult(plant.getCenter(),Direction.SOUTH,plant,false));
        player.setShiftKeyDown(false);
        home.getChunkAt(gatePos);
        home.setBlockAndUpdate(gatePos,IndustrialThreshold.THRESHOLD.get().defaultBlockState());
        ThresholdTests.frame(home,gatePos);
        var gate = (ThresholdEntity)home.getBlockEntity(gatePos);
        var charge = new CompoundTag();
        charge.putLong("Stored",40_000_000);
        gate.loadCustomOnly(charge,home.registryAccess());
        test.assertTrue(gate.open(),"gate failed to open");
        player.teleportTo(home,gatePos.getX()+.5,170,gatePos.getZ()+1.5,0,0);
        ThresholdTravel.enter(player,gate);
        long[] previous = new long[1];
        test.startSequence().thenExecuteAfter(330,() -> {
            test.assertTrue(home.isLoaded(gatePos) && home.isLoaded(sink),"home power site unloaded");
            previous[0] = ((BenchEntity)home.getBlockEntity(sink)).stored();
        }).thenExecuteAfter(20,() -> {
            test.assertTrue(home.isLoaded(sink) && ((BenchEntity)home.getBlockEntity(sink)).stored()>previous[0],
                    "remote generator did not deliver FE after the last local player left");
            home.getServer().getPlayerList().remove(player);
        }).thenWaitUntil(() -> test.assertTrue(!home.isLoaded(sink) && !home.isLoaded(gatePos),
                "unused expedition tickets retained the base"))
                .thenExecute(() -> com.mojang.logging.LogUtils.getLogger().info("HOME_POWER_VERIFIED"))
                .thenSucceed();
    }
}
