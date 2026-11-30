package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;

public final class ThresholdBlock extends Block implements EntityBlock {
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty OPEN =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("open");
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    public ThresholdBlock() {
        super(Properties.of().noOcclusion().strength(4).lightLevel(state -> state.getValue(OPEN) ? 13 : 0));
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ThresholdEntity gate) {
            if (player.isShiftKeyDown() && player instanceof net.minecraft.server.level.ServerPlayer viewer) {
                PowerMenu.open(viewer, gate);
                return net.minecraft.world.InteractionResult.CONSUME;
            }
            if (gate.state() == ThresholdController.State.OPEN && player instanceof net.minecraft.server.level.ServerPlayer traveler) {
                if (ThresholdFrame.assembled(level,pos)) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("field.it.walk_in"),true);
                    return net.minecraft.world.InteractionResult.CONSUME;
                }
                try {
                    dev.industrialthreshold.expedition.ThresholdTravel.enter(traveler,gate);
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException failure) {
                    player.displayClientMessage(net.minecraft.network.chat.ComponentUtils.fromMessage(failure.getRawMessage()),true);
                }
                return net.minecraft.world.InteractionResult.CONSUME;
            }
            if (level.dimension() == Level.OVERWORLD) gate.open();
            String key = "threshold.industrial_threshold." + gate.state().name().toLowerCase(java.util.Locale.ROOT);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(key,gate.getEnergyStored()),true);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void animateTick(BlockState state, Level world, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!state.getValue(OPEN) || !ThresholdFrame.assembled(world, pos)) return;
        world.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                pos.getX()+random.nextDouble(), pos.getY()+1+2*random.nextDouble(), pos.getZ()+random.nextDouble(),
                (random.nextDouble()-.5)*.035, .025, (random.nextDouble()-.5)*.035);
    }

    @Override public void stepOn(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.Entity entity) {
        super.stepOn(level,pos,state,entity);
        if (entity instanceof net.minecraft.server.level.ServerPlayer player && level.getBlockEntity(pos) instanceof ThresholdEntity gate)
            ThresholdFrame.cross(player,pos,gate);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThresholdEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != IndustrialThreshold.THRESHOLD_ENTITY.get()) return null;
        return (world, pos, block, entity) -> ((ThresholdEntity) entity).serverTick();
    }
}
