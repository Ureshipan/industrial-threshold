package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;

public final class GatewayBlock extends Block implements EntityBlock {
    public GatewayBlock() {
        super(Properties.of().noOcclusion().strength(4));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        if (level instanceof net.minecraft.server.level.ServerLevel && level.getBlockEntity(pos) instanceof GatewayEntity gateway)
            gateway.initializePlacement(placer instanceof net.minecraft.server.level.ServerPlayer player ? player.getUUID() : null);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof GatewayEntity gateway) {
            if (!player.isShiftKeyDown()) {
                PowerMenu.open(serverPlayer, gateway);
                return net.minecraft.world.InteractionResult.CONSUME;
            }
            var key = gateway.configure(serverPlayer);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "gateway.industrial_threshold." + key, gateway.getEnergyStored()), true);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GatewayEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != IndustrialThreshold.GATEWAY_ENTITY.get()) return null;
        return (world, pos, block, entity) -> ((GatewayEntity) entity).serverTick((net.minecraft.server.level.ServerLevel) world);
    }
}
