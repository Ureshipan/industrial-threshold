package dev.industrialthreshold.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SampleBenchBlock extends Block {
    private static final VoxelShape SHAPE=Block.box(0,0,0,16,12,16);
    public SampleBenchBlock() { super(Properties.of().strength(2).noOcclusion()); }
    @Override protected VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer operator && player.canInteractWithBlock(pos,0)) {
            for (var side : Direction.Plane.HORIZONTAL) {
                var other=pos.relative(side);
                if (level.isLoaded(other) && level.getBlockEntity(other) instanceof LaboratoryEntity lab) {
                    operator.displayClientMessage(lab.interact(operator,hand),false);
                    return ItemInteractionResult.CONSUME;
                }
            }
            player.displayClientMessage(Component.translatable("field.it.bench_help"),true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
