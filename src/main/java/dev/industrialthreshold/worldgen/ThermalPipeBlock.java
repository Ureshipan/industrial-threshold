package dev.industrialthreshold.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ThermalPipeBlock extends RotatedPillarBlock {
    private static final VoxelShape X_PIPE = box(0,3,3,16,13,13);
    private static final VoxelShape Y_PIPE = box(3,0,3,13,16,13);
    private static final VoxelShape Z_PIPE = box(3,3,0,13,13,16);

    public ThermalPipeBlock() { super(Properties.of().strength(3).noOcclusion()); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AXIS)) {
            case X -> X_PIPE;
            case Y -> Y_PIPE;
            case Z -> Z_PIPE;
        };
    }
}
