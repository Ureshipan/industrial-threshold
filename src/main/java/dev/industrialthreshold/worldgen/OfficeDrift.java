package dev.industrialthreshold.worldgen;

import dev.industrialthreshold.core.EnergyConfig;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.reality.StabilityService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

public final class OfficeDrift {
    public static int afterDeparture(ServerLevel level, BlockPos lastPosition) {
        if (level.dimension() != ThresholdTravel.LEVEL_ZERO || EnergyConfig.SHIFT_LIMIT.get() == 0) return 0;
        for (var player : level.getServer().getPlayerList().getPlayers())
            if (StabilityService.hasField(player.level())) return 0;
        var area = new ChunkPos(lastPosition);
        var chunk = level.getChunkSource().getChunkNow(area.x, area.z);
        if (chunk == null || !StabilityService.permitsShift(level, area.toLong())) return 0;
        long last = chunk.getData(StructureProtection.LAST_SHIFT);
        long now = level.getGameTime();
        if (last >= 0 && now-last < EnergyConfig.SHIFT_INTERVAL.get()*20L
                || level.random.nextDouble() >= EnergyConfig.SHIFT_CHANCE.get()) return 0;
        int start = level.random.nextInt(196);
        int changed = 0;
        // Prefer the bay's occasional landmark. Visit each interior column at most once.
        for (int i = -1; i < 196 && changed < EnergyConfig.SHIFT_LIMIT.get(); i++) {
            int index = (start+i+196)%196;
            int x = i < 0 ? 10 : 1+index%14;
            int z = i < 0 ? 2 : 1+index/14;
            if (i >= 0 && x == 10 && z == 2) continue;
            var pos = new BlockPos(area.getMinBlockX()+x, 65, area.getMinBlockZ()+z);
            if (shift(level, pos)) changed++;
        }
        if (changed > 0) {
            chunk.setData(StructureProtection.LAST_SHIFT, now);
            chunk.setUnsaved(true);
        }
        return changed;
    }

    static boolean shift(ServerLevel level, BlockPos pos) {
        var base = level.getBlockState(pos);
        boolean wall = base.is(IndustrialThreshold.WALLPAPER.get());
        if (!wall && !base.is(IndustrialThreshold.CABINET.get())) return false;
        int height = wall ? 4 : 1;
        if (!level.getEntities(null, new AABB(pos).expandTowards(0,height-1,0)).isEmpty()) return false;
        if (!StructureProtection.protectedAt(level,pos.below())) return false;
        var top = pos.above(height);
        if (wall ? !StructureProtection.protectedAt(level, top) : !level.isEmptyBlock(top)) return false;
        for (int y = 0; y < height; y++) {
            var row = pos.above(y);
            if (!level.getBlockState(row).equals(base) || !StructureProtection.protectedAt(level,row)) return false;
            int joined = 0;
            for (var side : Direction.Plane.HORIZONTAL) {
                var near = row.relative(side);
                if (level.isEmptyBlock(near)) continue;
                if (!wall || !level.getBlockState(near).is(base.getBlock())
                        || ++joined > 1 || !StructureProtection.protectedAt(level, near)) return false;
            }
        }
        int next = (base.getValue(OfficeFixture.OFFSET) + 1 + level.random.nextInt(4)) % 5;
        for (int y = 0; y < height; y++)
            level.setBlock(pos.above(y), base.setValue(OfficeFixture.OFFSET, next), 2);
        return true;
    }
}
