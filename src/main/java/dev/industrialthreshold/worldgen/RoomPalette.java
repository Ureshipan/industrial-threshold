package dev.industrialthreshold.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;

public record RoomPalette(Block floor, Block wall, Block ceiling, Block lamp) {
    public static final RoomPalette DEFAULT = new RoomPalette(Blocks.BROWN_TERRACOTTA,
            Blocks.YELLOW_TERRACOTTA, Blocks.SMOOTH_SANDSTONE, Blocks.SEA_LANTERN);

    private static final Codec<Block> MATERIAL = ResourceLocation.CODEC.flatXmap(
            id -> BuiltInRegistries.BLOCK.getOptional(id).map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "Unknown room material " + id)),
            block -> DataResult.success(BuiltInRegistries.BLOCK.getKey(block))).validate(block -> {
                var state = block.defaultBlockState();
                if (block instanceof FallingBlock || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                        || !state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                    return DataResult.error(() -> "Room material must be a stationary full block: "
                            + BuiltInRegistries.BLOCK.getKey(block));
                }
                return DataResult.success(block);
            });

    public static final Codec<RoomPalette> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MATERIAL.fieldOf("floor").forGetter(RoomPalette::floor),
            MATERIAL.fieldOf("wall").forGetter(RoomPalette::wall),
            MATERIAL.fieldOf("ceiling").forGetter(RoomPalette::ceiling),
            MATERIAL.fieldOf("lamp").forGetter(RoomPalette::lamp)
    ).apply(instance, RoomPalette::new));
}
