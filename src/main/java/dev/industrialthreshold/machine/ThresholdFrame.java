package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public final class ThresholdFrame {
    private static final String LAST_FRAME = "industrial_threshold:last_frame";

    public static void leaveFrame(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().dimension() == Level.OVERWORLD) {
            var data = player.getPersistentData();
            if (data.contains(LAST_FRAME) && player.blockPosition().below().asLong() != data.getLong(LAST_FRAME))
                data.remove(LAST_FRAME);
        }
    }

    private ThresholdFrame() {}

    public static boolean assembled(Level level, BlockPos base) {
        return width(level, base) != null;
    }

    public static Direction width(Level level, BlockPos base) {
        if (!level.getBlockState(base).is(IndustrialThreshold.THRESHOLD.get())) return null;
        boolean modular = level.getBlockState(base.above(3)).is(IndustrialThreshold.COIL.get());
        if (!modular && !level.getBlockState(base.above(3)).is(Blocks.COPPER_BLOCK)) return null;
        for (var side : new Direction[]{Direction.EAST, Direction.SOUTH}) {
            boolean complete = true;
            for (int y=1; y<=3; y++) {
                var row=base.above(y);
                var support = modular ? IndustrialThreshold.BUS.get() : Blocks.IRON_BLOCK;
                if (!level.getBlockState(row.relative(side)).is(support)
                        || !level.getBlockState(row.relative(side.getOpposite())).is(support)) { complete=false; break; }
            }
            if (complete && level.isEmptyBlock(base.above()) && level.isEmptyBlock(base.above(2))) return side;
        }
        return null;
    }

    static void cross(ServerPlayer p, BlockPos base, ThresholdEntity gate) {
        if (p.level().dimension()!=Level.OVERWORLD || p.isSpectator() || p.isPassenger() || p.isVehicle()
                || gate.state()!=ThresholdController.State.OPEN || !assembled(p.level(),base)) return;
        var data = p.getPersistentData();
        if (data.contains(LAST_FRAME) && data.getLong(LAST_FRAME) == base.asLong()) return;
        try {
            ThresholdTravel.enter(p,gate);
            data.putLong(LAST_FRAME, base.asLong());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException failure) {
            if (p.tickCount % 20 == 0) p.displayClientMessage(net.minecraft.network.chat.ComponentUtils.fromMessage(failure.getRawMessage()),true);
        }
    }
}
