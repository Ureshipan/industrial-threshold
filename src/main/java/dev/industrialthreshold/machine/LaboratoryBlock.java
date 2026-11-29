package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class LaboratoryBlock extends Block implements EntityBlock {
    public LaboratoryBlock() { super(Properties.of().noOcclusion().strength(4)); }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer operator && player.canInteractWithBlock(pos, 0)
                && level.getBlockEntity(pos) instanceof LaboratoryEntity lab) {
            if (player.isShiftKeyDown()) PowerMenu.open(operator, lab);
            else operator.displayClientMessage(lab.interact(operator, hand), false);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new LaboratoryEntity(pos, state); }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != IndustrialThreshold.LAB_ENTITY.get()) return null;
        return (world, pos, block, entity) -> ((LaboratoryEntity)entity).serverTick();
    }
}
