package dev.industrialthreshold.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.industrialthreshold.topology.SectorPlan;
import dev.industrialthreshold.topology.RoomWeights;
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

public final class LevelZeroGenerator extends FlatLevelSource {
    public static final MapCodec<LevelZeroGenerator> TYPE = RecordCodecBuilder.mapCodec(instance -> instance.group(
            FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(LevelZeroGenerator::settings),
            RoomPalette.CODEC.optionalFieldOf("palette", RoomPalette.DEFAULT).forGetter(generator -> generator.palette),
            RoomWeightsCodec.CODEC.optionalFieldOf("room_weights", RoomWeights.DEFAULT).forGetter(generator -> generator.weights)
    ).apply(instance, LevelZeroGenerator::new));
    private final RoomPalette palette;
    private final RoomWeights weights;
    private static final ResourceLocation SALT = ResourceLocation.fromNamespaceAndPath("industrial_threshold", "level_0_v1");

    public LevelZeroGenerator(FlatLevelGeneratorSettings settings, RoomPalette palette, RoomWeights weights) {
        super(settings);
        this.palette = palette;
        this.weights = weights;
    }
    @Override protected MapCodec<? extends ChunkGenerator> codec() { return TYPE; }

    private static SectorPlan plan(RandomState random, int x, int z) {
        long seed = random.getOrCreateRandomFactory(SALT).at(0,0,0).nextLong();
        return new SectorPlan(seed, Math.floorDiv(x,64), Math.floorDiv(z,64));
    }

    private boolean wall(SectorPlan plan, int x, int z) {
        int u = Math.floorMod(x,8), v = Math.floorMod(z,8);
        int roomX = Math.floorMod(x,64)/8, roomZ = Math.floorMod(z,64)/8;
        boolean doorwayX = u == 3 || u == 4;
        boolean doorwayZ = v == 3 || v == 4;
        return plan.template(roomX,roomZ,weights).solid(u,v)
                || (u == 0 && !(doorwayZ && plan.west(roomX,roomZ)))
                || (u == 7 && !(doorwayZ && plan.east(roomX,roomZ)))
                || (v == 0 && !(doorwayX && plan.north(roomX,roomZ)))
                || (v == 7 && !(doorwayX && plan.south(roomX,roomZ)));
    }

    private Block material(int x, int y, int z, boolean wall) {
        return switch (y) {
            case 63,70 -> Blocks.BEDROCK;
            case 64 -> palette.floor();
            case 69 -> (x & 7) == 4 && (z & 7) == 4 ? palette.lamp() : palette.ceiling();
            default -> wall ? palette.wall() : Blocks.AIR;
        };
    }

    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        int originX = chunk.getPos().getMinBlockX(), originZ = chunk.getPos().getMinBlockZ();
        var plan = plan(random, originX, originZ);
        var pos = new BlockPos.MutableBlockPos();
        var surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            boolean wall = wall(plan, originX+x, originZ+z);
            for (int y = 63; y <= 70; y++) {
                var state = material(originX+x,y,originZ+z,wall).defaultBlockState();
                if (state.isAir()) continue;
                chunk.setBlockState(pos.set(originX+x,y,originZ+z),state,false);
                surface.update(x,y,z,state);
                floor.update(x,y,z,state);
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override public int getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor level,RandomState random) { return 71; }

    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor level,RandomState random) {
        BlockState[] column = new BlockState[level.getHeight()];
        Arrays.fill(column, Blocks.AIR.defaultBlockState());
        boolean wall = wall(plan(random,x,z),x,z);
        for (int y = 63; y <= 70; y++) if (!level.isOutsideBuildHeight(y))
            column[y-level.getMinBuildHeight()] = material(x,y,z,wall).defaultBlockState();
        return new NoiseColumn(level.getMinBuildHeight(),column);
    }
}
