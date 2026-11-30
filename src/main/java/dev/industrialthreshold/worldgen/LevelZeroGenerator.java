package dev.industrialthreshold.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.industrialthreshold.topology.SectorPlan;
import dev.industrialthreshold.topology.RoomWeights;
import dev.industrialthreshold.topology.OfficeBay;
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
            RoomWeightsCodec.CODEC.optionalFieldOf("room_weights", RoomWeights.DEFAULT).forGetter(generator -> generator.weights),
            com.mojang.serialization.Codec.intRange(1, 2).optionalFieldOf("layout_version", 1).forGetter(generator -> generator.layoutVersion)
    ).apply(instance, LevelZeroGenerator::new));
    private final int layoutVersion;
    private final RoomPalette palette;
    private final RoomWeights weights;
    private static final ResourceLocation SALT = ResourceLocation.fromNamespaceAndPath("industrial_threshold", "level_0_v1");

    public LevelZeroGenerator(FlatLevelGeneratorSettings settings, RoomPalette palette, RoomWeights weights, int layoutVersion) {
        super(settings);
        this.layoutVersion = layoutVersion;
        this.palette = palette;
        this.weights = weights;
    }
    @Override protected MapCodec<? extends ChunkGenerator> codec() { return TYPE; }

    public static SectorPlan plan(RandomState random, int x, int z) {
        long seed = random.getOrCreateRandomFactory(SALT).at(0,0,0).nextLong();
        return new SectorPlan(seed, Math.floorDiv(x,64), Math.floorDiv(z,64));
    }

    private boolean wall(SectorPlan plan, OfficeBay bay, int x, int z) {
        int sx = x & 63, sz = z & 63;
        if (layoutVersion == 2) {
            if (sx == 0 || sx == 63) return !((sz & 7) >= 2 && (sz & 7) <= 5
                    && (sx == 0 ? plan.west(0, sz/8) : plan.east(7, sz/8)));
            if (sz == 0 || sz == 63) return !((sx & 7) >= 2 && (sx & 7) <= 5
                    && (sz == 0 ? plan.north(sx/8, 0) : plan.south(sx/8, 7)));
            return bay.solid(x, z);
        }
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

    private Block material(int x, int y, int z, boolean wall, OfficeBay bay) {
        return switch (y) {
            case 63,70 -> Blocks.BEDROCK;
            case 64 -> palette.floor();
            case 69 -> ((x & 7) == 4 || layoutVersion == 2 && (x & 7) == 5) && (z & 7) == 4 ? palette.lamp() : palette.ceiling();
            default -> {
                if (layoutVersion == 2 && !wall && bay.landmark() && y == 65 && (x & 15) == 10 && (z & 15) == 2)
                    yield dev.industrialthreshold.core.IndustrialThreshold.CABINET.get();
                yield wall ? palette.wall() : Blocks.AIR;
            }
        };
    }

    final class Room {
        final SectorPlan sector;
        final OfficeBay bay;
        final OfficeBay original;
        Room(SectorPlan sector, OfficeBay original, OfficeBay bay) {
            this.sector = sector;
            this.original = original;
            this.bay = bay;
        }

        BlockState state(int x, int y, int z) {
            if (y < 63 || y > 70) return Blocks.AIR.defaultBlockState();
            int u = x & 15, v = z & 15;
            boolean rim = u < 2 || v < 2 || u > 13 || v > 13;
            boolean doorway = Math.abs(v-4) <= 1 && (Math.abs(u-4) <= 1 || Math.abs(u-11) <= 1);
            var shape = rim || doorway ? original : bay;
            return material(x, y, z, wall(sector, shape, x, z), shape).defaultBlockState();
        }
    }

    Room room(RandomState random, net.minecraft.world.level.ChunkPos chunk, int variant) {
        var sector = plan(random, chunk.getMinBlockX(), chunk.getMinBlockZ());
        int x = chunk.getMinBlockX(), z = chunk.getMinBlockZ();
        var original = OfficeBay.at(sector,x,z,weights);
        return new Room(sector, original, variant == 0 ? original : OfficeBay.layout(sector,x,z,weights,variant));
    }

    boolean mayReplan(Room room, net.minecraft.world.level.ChunkPos chunk) {
        var site = room.sector.site();
        return layoutVersion == 2 && !room.bay.landmark() && (Math.abs((long)chunk.x)>1 || Math.abs((long)chunk.z)>1)
                && (site.x() >> 4 != chunk.x || site.z() >> 4 != chunk.z);
    }

    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        int originX = chunk.getPos().getMinBlockX(), originZ = chunk.getPos().getMinBlockZ();
        var plan = plan(random, originX, originZ);
        var bay = OfficeBay.at(plan, originX, originZ, weights);
        var pos = new BlockPos.MutableBlockPos();
        var surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            boolean wall = wall(plan, bay, originX+x, originZ+z);
            for (int y = 63; y <= 70; y++) {
                var state = material(originX+x,y,originZ+z,wall,bay).defaultBlockState();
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
        var plan = plan(random,x,z);
        var bay = OfficeBay.at(plan, x, z, weights);
        boolean wall = wall(plan,bay,x,z);
        for (int y = 63; y <= 70; y++) if (!level.isOutsideBuildHeight(y))
            column[y-level.getMinBuildHeight()] = material(x,y,z,wall,bay).defaultBlockState();
        return new NoiseColumn(level.getMinBuildHeight(),column);
    }
}
