package dev.industrialthreshold.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

public final class DeepGenerator extends FlatLevelSource {
    public enum Landscape implements StringRepresentable {
        PIPES, STATION, POOLS, HILLS, ORIGIN;
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final MapCodec<DeepGenerator> TYPE = RecordCodecBuilder.mapCodec(i -> i.group(
            FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(DeepGenerator::settings),
            StringRepresentable.fromEnum(Landscape::values).fieldOf("landscape").forGetter(g -> g.landscape),
            WarehousePalette.CODEC.fieldOf("palette").forGetter(g -> g.palette),
            DeepProfile.CODEC.fieldOf("profile").forGetter(DeepGenerator::profile)
    ).apply(i, DeepGenerator::new));
    private final DeepProfile profile;
    public DeepProfile profile() { return profile; }
    private final Landscape landscape;
    private final WarehousePalette palette;
    private final ResourceLocation salt;
    private final boolean gantry,instruments;

    DeepGenerator(FlatLevelGeneratorSettings settings, Landscape landscape, WarehousePalette palette, DeepProfile profile) {
        super(settings);
        this.profile = profile;
        this.landscape = landscape;
        this.palette = palette;
        gantry=profile.landmarks().contains(DeepProfile.Landmark.GANTRY);
        instruments=profile.landmarks().contains(DeepProfile.Landmark.INSTRUMENT_RACK);
        salt = ResourceLocation.fromNamespaceAndPath("industrial_threshold", landscape.getSerializedName());
    }

    @Override protected MapCodec<? extends ChunkGenerator> codec() { return TYPE; }

    private int topY() { return landscape==Landscape.ORIGIN ? OriginHall.ROOF : 75; }

    private record Column(int x, int z, int u, int v, int width, int hill, int layout) {}

    private Column column(RandomState random, int x, int z) {
        var factory = random.getOrCreateRandomFactory(salt);
        int width = profile.variant(factory.at(x >> 5, 0, z >> 5));
        int offset = factory.at(0,0,0).nextInt(1024);
        int hill = 66 + (int)Math.round(3*Math.sin((x+offset)*.073) + 2*Math.cos((z-offset)*.11));
        return new Column(x,z,x & 31,z & 31,width,hill,landscape==Landscape.ORIGIN ? profile.variant(factory.at(x>>6,189,z>>6)) : 0);
    }

    Landscape landscape() { return landscape; }

    boolean reserved(RandomState random, ChunkPos area) {
        // All deep arrivals, pipe survey joints and Origin contract sites use (4,4) or (7,7) on a 32-block grid.
        if ((area.x & 1) == 0 && (area.z & 1) == 0) return true;
        return switch (landscape) {
            case HILLS -> profile.landmarks().contains(DeepProfile.Landmark.COTTAGE)
                    && column(random,area.getMinBlockX(),area.getMinBlockZ()).width == 0;
            case STATION -> (area.z & 1) == 1 && profile.landmarks().contains(DeepProfile.Landmark.SWITCHBOARD);
            case ORIGIN -> {
                int x = area.x & 3, z = area.z & 3;
                // Both orientations of the gantries, maintenance stairs and instrument racks.
                yield (gantry && ((x == 0 && z <= 1) || (z == 0 && x <= 1) || (x >= 2 && z >= 2)))
                        || (instruments && (x == 1 && z <= 1 || z == 1 && x <= 1));
            }
            default -> false;
        };
    }

    LandscapeDrift.Terrain terrain(RandomState random, ChunkPos area) {
        Column[] columns = new Column[256];
        for (int x=0; x<16; x++) for (int z=0; z<16; z++)
            columns[x*16+z] = column(random,area.getMinBlockX()+x,area.getMinBlockZ()+z);
        return (x,y,z) -> y < 56 || y > topY() ? Blocks.AIR.defaultBlockState()
                : state(columns[(x & 15)*16+(z & 15)],y);
    }

    private Block material(Column c, int y) {
        int u = c.u, v = c.v;
        if (y == 56) return Blocks.BEDROCK;
        if (landscape == Landscape.ORIGIN)
            return OriginHall.material(c.x,c.z,c.width,c.layout,y,palette,gantry,instruments);
        if (landscape == Landscape.HILLS) {
            // A level building terrace surrounded by smoothly rising slopes.
            int distance = Math.max(Math.abs(u-16), Math.abs(v-16));
            int ground = c.width == 0 ? 66 + (int)Math.round((c.hill-66)*Math.clamp((distance-5)/7.0,0,1)) : c.hill;
            if (y < ground) return Blocks.DIRT;
            if (y == ground) return c.width == 0 && u == 16 && v < 14 ? Blocks.DIRT_PATH : palette.floor();
            if (c.width == 0 && distance <= 4 && profile.landmarks().contains(DeepProfile.Landmark.COTTAGE)) {
                if (y >= 71 && y <= 74 && Math.abs(u-16) <= 74-y && Math.abs(v-16) <= 4) return palette.ceiling();
                if (distance == 3 && y < 71 && !(u == 16 && v == 13 && y < 69))
                    return y == 69 && (u == 16 || v == 16) ? Blocks.GLASS : palette.wall();
            }
            return Blocks.AIR;
        }

        boolean pool = landscape == Landscape.POOLS && u > 6 && u < 27 && v > 6 && v < 27;
        if (y <= 64) {
            int depth = Math.min(Math.min(u-6,27-u),Math.min(v-6,27-v));
            return pool && y > 64-Math.min(1+c.width,depth) ? Blocks.WATER : palette.floor();
        }
        int roof = switch (landscape) { case PIPES -> 70; case STATION -> 72; default -> 75; };
        if (y > roof) return Blocks.AIR;
        if (y == roof) {
            boolean lit = (u & 7) == 4 && (v & 15) == 4;
            if (landscape == Landscape.POOLS) lit = u == 5 || (v == 24 && u >= 12 && u <= 25);
            return lit ? palette.lamp() : palette.ceiling();
        }
        if (landscape == Landscape.POOLS && profile.landmarks().contains(DeepProfile.Landmark.BASIN_LIGHT) && y == 65 && (u == 6 || u == 27) && (v & 7) == 4) return palette.lamp();
        boolean solid = switch (landscape) {
            case PIPES -> u >= 8+c.width && v >= 8 && !(u < 21 && v < 16+c.width);
            case STATION -> (u == 10 || v == 20) && (u == 10 ? v : u) > 6+c.width
                    && (u == 10 ? v : u) < 28 || u > 16 && u < 21 && v > 11 && v < 18 && y < 68;
            case POOLS -> (u == 2 || u == 27) && (v == 2 || v == 27)
                    || u == 0 && v > 8 && v < 28 && (v < 14 || v > 19 || y > 70);
            default -> false;
        };
        if (solid) return palette.wall();
        if (landscape == Landscape.PIPES && profile.landmarks().contains(DeepProfile.Landmark.PIPEWORK) && (u == 7 || v == 7) && y == 68)
            return dev.industrialthreshold.core.IndustrialThreshold.PIPE.get();
        if (landscape == Landscape.STATION && profile.landmarks().contains(DeepProfile.Landmark.SWITCHBOARD) && v == 19 && u > 13 && u < 20 && y == 67)
            return Blocks.CUT_COPPER;
        if (landscape == Landscape.STATION && profile.landmarks().contains(DeepProfile.Landmark.SWITCHBOARD) && v == 19 && u >= 13 && u <= 15 && y == 65)
            return dev.industrialthreshold.core.IndustrialThreshold.CABINET.get();
        return Blocks.AIR;
    }

    private BlockState state(Column col,int y) {
        var block = material(col,y);
        if (block == dev.industrialthreshold.core.IndustrialThreshold.PIPE.get())
            return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS,col.u == 7 ? net.minecraft.core.Direction.Axis.Z : net.minecraft.core.Direction.Axis.X);
        return block.defaultBlockState();
    }

    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        var top = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        var pos = new BlockPos.MutableBlockPos();
        for (int x=0;x<16;x++) for (int z=0;z<16;z++) {
            var col = column(random,chunk.getPos().getMinBlockX()+x,chunk.getPos().getMinBlockZ()+z);
            for (int y=56;y<=topY();y++) {
                var state = state(col,y);
                if (state.isAir()) continue;
                chunk.setBlockState(pos.set(col.x,y,col.z),state,false);
                top.update(x,y,z,state);
                floor.update(x,y,z,state);
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor level,RandomState random) {
        var col = column(random,x,z);
        var states = new BlockState[level.getHeight()];
        Arrays.fill(states, Blocks.AIR.defaultBlockState());
        for (int y=56;y<=topY();y++) if (!level.isOutsideBuildHeight(y)) states[y-level.getMinBuildHeight()] = state(col,y);
        return new NoiseColumn(level.getMinBuildHeight(),states);
    }

    @Override public int getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor level,RandomState random) {
        var col = column(random,x,z);
        for (int y=topY();y>=56;y--) if (type.isOpaque().test(material(col,y).defaultBlockState())) return y+1;
        return level.getMinBuildHeight();
    }
}
