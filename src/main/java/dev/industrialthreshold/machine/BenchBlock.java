package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;

public final class BenchBlock extends Block implements EntityBlock {
    public BenchBlock() {
        super(Properties.of().noOcclusion().strength(-1, 3600000).noLootTable());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BenchEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != IndustrialThreshold.BENCH.get() || !state.is(IndustrialThreshold.SOURCE.get())) return null;
        return (world, pos, block, entity) -> ((BenchEntity) entity).push();
    }
}
