package dev.industrialthreshold.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

record WarehousePalette(Block floor, Block wall, Block ceiling, Block lamp) {
    static final WarehousePalette ORIGINAL = new WarehousePalette(
            Blocks.SMOOTH_STONE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.SEA_LANTERN);

    private static final Codec<Block> MATERIAL = BuiltInRegistries.BLOCK.byNameCodec().validate(block -> {
        var state = block.defaultBlockState();
        if (state.hasBlockEntity() || !state.getFluidState().isEmpty()
                || !state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO))
            return DataResult.error(() -> "Warehouse material must have full collision, no fluid and no block entity: " + block);
        return DataResult.success(block);
    });

    static final Codec<WarehousePalette> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MATERIAL.fieldOf("floor").forGetter(WarehousePalette::floor),
            MATERIAL.fieldOf("wall").forGetter(WarehousePalette::wall),
            MATERIAL.fieldOf("ceiling").forGetter(WarehousePalette::ceiling),
            MATERIAL.fieldOf("lamp").forGetter(WarehousePalette::lamp)
    ).apply(instance, WarehousePalette::new));
}
