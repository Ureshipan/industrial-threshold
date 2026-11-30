package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;

public final class AnchorBlock extends Block implements EntityBlock {
    public AnchorBlock() {
        super(Properties.of().noOcclusion().strength(4));
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof AnchorEntity entity && player.canInteractWithBlock(pos, 0)) {
            serverPlayer.openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (id, inventory, viewer) -> new AnchorMenu(id, inventory, entity), getName()));
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state,level,pos,oldState,moved);
        if (!oldState.is(this) && level instanceof net.minecraft.server.level.ServerLevel server)
            dev.industrialthreshold.worldgen.OfficeAnchors.update(server,pos,16);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && level instanceof net.minecraft.server.level.ServerLevel server)
            dev.industrialthreshold.worldgen.OfficeAnchors.update(server,pos,0);
        super.onRemove(state,level,pos,next,moved);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AnchorEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != IndustrialThreshold.ANCHOR_ENTITY.get()) return null;
        return (world, pos, block, entity) -> ((AnchorEntity) entity).serverTick();
    }
}
