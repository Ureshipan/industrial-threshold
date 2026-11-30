package dev.industrialthreshold.worldgen;

import dev.industrialthreshold.expedition.FieldPockets;
import dev.industrialthreshold.expedition.WarehouseSurvey;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;

/** Interior variants applied over the dimension's actual seed and datapack palette. */
final class LandscapeDrift {
    interface Terrain { BlockState state(int x, int y, int z); }
    private record Edit(BlockPos pos, BlockState state) {}
    private static final int VARIANTS = 5; // Original and four positions/orientations.

    static boolean regenerate(ServerLevel level, LevelChunk chunk, int variant) {
        var area = chunk.getPos();
        if (variant >= VARIANTS || Math.abs(area.x) <= 3 && Math.abs(area.z) <= 3) return false;
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        Terrain base;
        if (generator instanceof WarehouseGenerator warehouse) {
            if (WarehouseSurvey.scanChunk(area)) return false;
            base = warehouse.terrain(source.randomState(),area);
        } else if (generator instanceof DeepGenerator deep) {
            if (deep.reserved(source.randomState(),area) || deep.landscape() == DeepGenerator.Landscape.ORIGIN
                    && FieldPockets.reserves(level,area)) return false;
            base = deep.terrain(source.randomState(),area);
        } else return false;
        int top = generator instanceof DeepGenerator deep && deep.landscape() == DeepGenerator.Landscape.ORIGIN
                ? OriginHall.ROOF : 75;
        Terrain current = (x,y,z) -> state(generator,base,variant,x,y,z);
        if (!OfficeDrift.pristine(chunk,56,top,current)) return false;
        int start = level.random.nextInt(VARIANTS-1);
        for (int i=0; i<VARIANTS-1; i++) {
            int next = (variant+1+(start+i)%(VARIANTS-1))%VARIANTS;
            var edits = new ArrayList<Edit>();
            for (int x=area.getMinBlockX()+2; x<=area.getMaxBlockX()-2; x++)
                for (int z=area.getMinBlockZ()+2; z<=area.getMaxBlockZ()-2; z++)
                    for (int y=60; y<=top; y++) {
                        var expected = state(generator,base,next,x,y,z);
                        if (expected != chunk.getBlockState(new BlockPos(x,y,z)))
                            edits.add(new Edit(new BlockPos(x,y,z),expected));
                    }
            if (edits.isEmpty()) continue;
            for (var edit : edits) level.setBlock(edit.pos(),edit.state(),2);
            chunk.setData(StructureProtection.OFFICE_LAYOUT,next);
            chunk.setData(StructureProtection.LAST_SHIFT,level.getGameTime());
            chunk.setUnsaved(true);
            return true;
        }
        return false;
    }

    static BlockState state(ChunkGenerator generator, Terrain base, int variant, int x, int y, int z) {
        var original = base.state(x,y,z);
        if (variant == 0 || variant >= VARIANTS) return original;
        int u = x & 15, v = z & 15;
        if (u < 2 || u > 13 || v < 2 || v > 13) return original;
        boolean mirrored = variant > 2;
        int side = (variant & 1) == 1 ? 5 : 11;
        if (generator instanceof WarehouseGenerator) {
            // A free-standing rack in the open bay, clear of the central pier and both door sockets.
            int first = mirrored ? 7 : 9;
            if (u == side && v >= first && v <= first+4 && original.isAir()
                    && (y == 67 || y >= 65 && y < 67 && (v == first || v == first+4)))
                return Blocks.SMOOTH_STONE.defaultBlockState();
            return original;
        }
        var deep = (DeepGenerator)generator;
        int cross = mirrored ? v : u, along = mirrored ? u : v;
        if (deep.landscape() == DeepGenerator.Landscape.HILLS) {
            // A winding strip of exposed stone follows the original slope at exactly the same height.
            int bend = along >= 7 && along <= 10 ? 1 : 0;
            if (Math.abs(cross-side-bend) <= 1 && along >= 3 && along <= 12 && y >= 60 && y <= 72
                    && !original.isAir() && base.state(x,y+1,z).isAir())
                return Blocks.ANDESITE.defaultBlockState();
            return original;
        }
        if (!original.isAir() || cross != side || along < 3 || along > 12) return original;
        return switch (deep.landscape()) {
            case PIPES -> y == 69 ? Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                    mirrored ? Direction.Axis.X : Direction.Axis.Z) : original;
            case STATION -> y == 71 || y == 70 && (along == 3 || along == 12)
                    ? Blocks.WAXED_CUT_COPPER.defaultBlockState() : original;
            case POOLS -> y == 74 || y >= 70 && y < 74 && (along == 3 || along == 12)
                    ? Blocks.QUARTZ_PILLAR.defaultBlockState() : original;
            case ORIGIN -> y >= 75 && !base.state(x,y+1,z).isAir()
                    ? (along == 5 || along == 10 ? Blocks.SEA_LANTERN : Blocks.SMOOTH_QUARTZ).defaultBlockState() : original;
            default -> original;
        };
    }
}
