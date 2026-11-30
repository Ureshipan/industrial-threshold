package dev.industrialthreshold.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class OfficeFixture extends Block {
    public static final IntegerProperty OFFSET = IntegerProperty.create("offset", 0, 4);
    private static final VoxelShape[] SHAPES = {
        box(0,0,0,16,16,16), box(0,0,0,16,16,11), box(5,0,0,16,16,16),
        box(0,0,5,16,16,16), box(0,0,0,11,16,16)
    };

    public OfficeFixture(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(OFFSET, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OFFSET);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(OFFSET)];
    }
    @Override protected boolean useShapeForLightOcclusion(BlockState state) { return true; }
}
