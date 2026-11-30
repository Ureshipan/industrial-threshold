package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class RelayTests {
    @GameTest(template="bench",timeoutTicks=120)
    public static void relayConservationAndFallback(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(1,2,1));
        var next = pos.east(3);
        level.setBlockAndUpdate(pos,IndustrialThreshold.RELAY.get().defaultBlockState());
        level.setBlockAndUpdate(next,IndustrialThreshold.RELAY.get().defaultBlockState());
        level.setBlockAndUpdate(next.south(),IndustrialThreshold.SINK.get().defaultBlockState());
        var first = (SurveyRelay.Node)level.getBlockEntity(pos);
        var second = (SurveyRelay.Node)level.getBlockEntity(next);
        var sink = (BenchEntity)level.getBlockEntity(next.south());
        test.assertTrue(first.receiveEnergy(Integer.MAX_VALUE,true)==100000 && first.getEnergyStored()==0,"simulation mutated relay");
        first.receiveEnergy(100000,false);
        test.assertTrue(first.receiveEnergy(1,false)==0,"input exceeded limit");
        test.startSequence().thenWaitUntil(() -> test.assertTrue(sink.stored()>0,"remote delivery pending"))
            .thenExecute(() -> {
                test.assertTrue(sink.stored()==97010 && first.getEnergyStored()==0 && second.getEnergyStored()==0,"relay losses or cycle incorrect");
                level.setBlockAndUpdate(pos.north(),IndustrialThreshold.THRESHOLD.get().defaultBlockState());
            })
            .thenExecuteAfter(22, () -> first.receiveEnergy(100000,false))
            .thenWaitUntil(() -> test.assertTrue(((ThresholdEntity)level.getBlockEntity(pos.north())).getEnergyStored()==99000,"priority load not served"))
            .thenExecute(() -> {
                test.assertTrue(sink.stored()==97010,"lower priority load stole power");
                level.removeBlock(pos.north(),false);
                first.receiveEnergy(100000,false);
            })
            .thenWaitUntil(() -> test.assertTrue(sink.stored()==194020,"loss of primary did not restore backup"))
            .thenExecute(() -> {
                level.setBlockAndUpdate(pos.north(),IndustrialThreshold.THRESHOLD.get().defaultBlockState());
                level.setBlockAndUpdate(pos.south(),IndustrialThreshold.LAB.get().defaultBlockState());
                var settings = new net.minecraft.nbt.CompoundTag();
                settings.putString("Priority","RESEARCH");
                first.loadCustomOnly(settings,level.registryAccess());
                first.receiveEnergy(10_000,false);
            })
            .thenWaitUntil(() -> {
                int lab = ((LaboratoryEntity)level.getBlockEntity(pos.south())).getEnergyStored();
                int gate = ((ThresholdEntity)level.getBlockEntity(pos.north())).getEnergyStored();
                test.assertTrue(lab==9_000 && gate==0,"research priority: lab="+lab+", gate="+gate+", relay="+first.getEnergyStored());
            }).thenSucceed();
    }
}
