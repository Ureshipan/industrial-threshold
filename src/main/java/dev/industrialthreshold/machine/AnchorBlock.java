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
        super(Properties.of().strength(4));
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AnchorEntity entity) {
            var anchor = entity.controller();
            var status = net.minecraft.network.chat.Component.translatable(
                    "anchor.industrial_threshold.status", anchor.radius(), anchor.paid(), anchor.stored());
            if (level instanceof net.minecraft.server.level.ServerLevel server
                    && server.dimension() == dev.industrialthreshold.expedition.ThresholdTravel.LEVEL_ZERO) {
                var field = dev.industrialthreshold.reality.StabilityService.at(server, pos);
                status.append(net.minecraft.network.chat.Component.translatable(
                        "anchor.industrial_threshold.field", Math.round(field.value() * 100)));
            }
            player.displayClientMessage(status, true);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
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
