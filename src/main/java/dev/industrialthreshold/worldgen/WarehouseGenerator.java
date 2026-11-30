package dev.industrialthreshold.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.industrialthreshold.topology.WarehousePlan;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.blending.Blender;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

public final class WarehouseGenerator extends FlatLevelSource {
    public static final MapCodec<WarehouseGenerator> TYPE = RecordCodecBuilder.mapCodec(instance -> instance.group(
            FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(WarehouseGenerator::settings),
            WarehousePalette.CODEC.optionalFieldOf("palette", WarehousePalette.ORIGINAL).forGetter(generator -> generator.palette)
    ).apply(instance, WarehouseGenerator::new));
    private static final ResourceLocation SALT = ResourceLocation.fromNamespaceAndPath("industrial_threshold", "level_1_v1");

    private final WarehousePalette palette;

    public WarehouseGenerator(FlatLevelGeneratorSettings settings) { this(settings, WarehousePalette.ORIGINAL); }

    private WarehouseGenerator(FlatLevelGeneratorSettings settings, WarehousePalette palette) {
        super(settings);
        this.palette = palette;
    }

    @Override protected MapCodec<? extends ChunkGenerator> codec() { return TYPE; }

    private static WarehousePlan plan(RandomState random, int x, int z) {
        long seed = random.getOrCreateRandomFactory(SALT).at(0,0,0).nextLong();
        return new WarehousePlan(seed, Math.floorDiv(x,64), Math.floorDiv(z,64));
    }

    LandscapeDrift.Terrain terrain(RandomState random, net.minecraft.world.level.ChunkPos area) {
        var hall = plan(random, area.getMinBlockX(), area.getMinBlockZ());
        return (x,y,z) -> y < 63 || y > 75 ? Blocks.AIR.defaultBlockState()
                : material(x,y,z,hall.solid(x & 63,z & 63)).defaultBlockState();
    }

    private Block material(int x, int y, int z, boolean solid) {
        return switch (y) {
            case 63, 75 -> Blocks.BEDROCK;
            case 64 -> palette.floor();
            case 74 -> (x & 15) == 4 && (z & 15) == 4 ? palette.lamp() : palette.ceiling();
            default -> solid ? palette.wall() : Blocks.AIR;
        };
    }

    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        int originX = chunk.getPos().getMinBlockX(), originZ = chunk.getPos().getMinBlockZ();
        var plan = plan(random, originX, originZ);
        var pos = new BlockPos.MutableBlockPos();
        var surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            boolean wall = plan.solid(Math.floorMod(originX+x,64), Math.floorMod(originZ+z,64));
            for (int y = 63; y <= 75; y++) {
                var state = material(originX+x,y,originZ+z,wall).defaultBlockState();
                if (state.isAir()) continue;
                chunk.setBlockState(pos.set(originX+x,y,originZ+z),state,false);
                surface.update(x,y,z,state);
                floor.update(x,y,z,state);
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override public int getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor level,RandomState random) { return 76; }

    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor level,RandomState random) {
        BlockState[] column = new BlockState[level.getHeight()];
        Arrays.fill(column, Blocks.AIR.defaultBlockState());
        boolean wall = plan(random,x,z).solid(Math.floorMod(x,64), Math.floorMod(z,64));
        for (int y = 63; y <= 75; y++) if (!level.isOutsideBuildHeight(y))
            column[y-level.getMinBuildHeight()] = material(x,y,z,wall).defaultBlockState();
        return new NoiseColumn(level.getMinBuildHeight(),column);
    }
}
