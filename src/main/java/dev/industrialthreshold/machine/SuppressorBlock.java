package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;

public final class SuppressorBlock extends Block implements EntityBlock {
    public SuppressorBlock() { super(Properties.of().noOcclusion().strength(4)); }
    @Override protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer viewer && level.getBlockEntity(pos) instanceof SuppressorEntity device)
            PowerMenu.open(viewer, device);
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SuppressorEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server) || type != IndustrialThreshold.SUPPRESSOR_ENTITY.get()) return null;
        return (world, pos, block, entity) -> ((SuppressorEntity)entity).serverTick(server);
    }
}
