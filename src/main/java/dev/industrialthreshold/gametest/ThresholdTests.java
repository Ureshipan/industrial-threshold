package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.ThresholdController;
import dev.industrialthreshold.machine.ThresholdEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class ThresholdTests {
    static void frame(net.minecraft.server.level.ServerLevel level, BlockPos base) {
        for (int y = 1; y <= 3; y++) {
            level.setBlockAndUpdate(base.above(y).east(), IndustrialThreshold.BUS.get().defaultBlockState());
            level.setBlockAndUpdate(base.above(y).west(), IndustrialThreshold.BUS.get().defaultBlockState());
        }
        level.setBlockAndUpdate(base.above(3), IndustrialThreshold.COIL.get().defaultBlockState());
    }

    static void cross(net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        player.setPos(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5);
        var state = level.getBlockState(pos);
        state.getBlock().stepOn(level,pos,state,player);
    }

    @GameTest(template = "bench")
    public static void dismantledFrameCloses(GameTestHelper test) {
        var base = test.absolutePos(new BlockPos(1,1,1));
        var world = test.getLevel();
        world.setBlockAndUpdate(base,IndustrialThreshold.THRESHOLD.get().defaultBlockState());
        var gate = (ThresholdEntity)world.getBlockEntity(base);
        var charge = new net.minecraft.nbt.CompoundTag();
        charge.putLong("Stored",ThresholdController.CAPACITY);
        gate.loadCustomOnly(charge,world.registryAccess());
        frame(world,base);
        test.assertTrue(gate.open(),"complete frame failed to open");
        world.removeBlock(base.above(3),false);
        test.startSequence().thenExecuteAfter(2,() -> {
            test.assertTrue(gate.state() == ThresholdController.State.READY,"dismantled frame stayed open");
            test.assertTrue(gate.getEnergyStored() == ThresholdController.CAPACITY-ThresholdController.OPEN_COST,
                    "dismantled frame consumed holding power");
        }).thenSucceed();
    }

    @GameTest(template = "bench", timeoutTicks = 500)
    public static void disconnectedThresholdExpires(GameTestHelper test) {
        var source = new BlockPos(0,1,0);
        var sink = source.east();
        test.setBlock(sink, IndustrialThreshold.THRESHOLD.get());
        test.setBlock(source, IndustrialThreshold.SOURCE.get());
        var gate = (ThresholdEntity)test.getLevel().getBlockEntity(test.absolutePos(sink));
        test.startSequence()
                .thenWaitUntil(() -> test.assertTrue(gate.state() == ThresholdController.State.READY, "charging"))
                .thenExecute(() -> {
                    test.setBlock(source, Blocks.AIR);
                    long before = gate.getEnergyStored();
                    for (int y=1; y<=3; y++) {
                        test.setBlock(sink.above(y).east(),Blocks.IRON_BLOCK);
                        test.setBlock(sink.above(y).west(),Blocks.IRON_BLOCK);
                    }
                    test.setBlock(sink.above(3),Blocks.COPPER_BLOCK);
                    test.assertFalse(gate.open(),"legacy arch opened");
                    test.assertTrue(gate.getEnergyStored() == before,"invalid arch spent FE");
                    frame(test.getLevel(),test.absolutePos(sink));
                    test.assertTrue(gate.open() && !gate.open(), "opening requires a fresh charge");
                    test.assertTrue(gate.getEnergyStored() == before - ThresholdController.OPEN_COST, "opening debit");
                })
                .thenWaitUntil(() -> test.assertTrue(gate.state() == ThresholdController.State.BROWNOUT, "waiting for power loss"))
                .thenExecuteAfter(198, () -> test.assertTrue(gate.state() == ThresholdController.State.BROWNOUT, "closed early"))
                .thenExecuteAfter(1, () -> test.assertTrue(!gate.open() && gate.state() == ThresholdController.State.OFF, "failed to close"))
                .thenSucceed();
    }
}
