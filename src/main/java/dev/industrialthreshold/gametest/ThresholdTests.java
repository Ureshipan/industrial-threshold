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
                    test.assertTrue(gate.open() && !gate.open(), "opening requires a fresh charge");
                    test.assertTrue(gate.getEnergyStored() == before - ThresholdController.OPEN_COST, "opening debit");
                })
                .thenWaitUntil(() -> test.assertTrue(gate.state() == ThresholdController.State.BROWNOUT, "waiting for power loss"))
                .thenExecuteAfter(198, () -> test.assertTrue(gate.state() == ThresholdController.State.BROWNOUT, "closed early"))
                .thenExecuteAfter(1, () -> test.assertTrue(!gate.open() && gate.state() == ThresholdController.State.OFF, "failed to close"))
                .thenSucceed();
    }
}
