package dev.industrialthreshold.worldgen;

import dev.industrialthreshold.expedition.ThresholdTravel;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/** Retains the footprint of an office outpost even when its anchor loads after the room. */
public final class OfficeAnchors extends SavedData {
    private final Map<Long, Map<BlockPos,Integer>> positions = new HashMap<>();
    private CompoundTag unsupported;

    private static OfficeAnchors get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(OfficeAnchors::new, OfficeAnchors::load),
                "industrial_threshold_office_anchors");
    }

    private static OfficeAnchors load(CompoundTag tag, HolderLookup.Provider registries) {
        var index = new OfficeAnchors();
        long[] anchors = tag.getLongArray("Anchors");
        int[] radii = tag.getIntArray("Radii");
        if (tag.getInt("Version") != 1 || !tag.contains("Anchors", Tag.TAG_LONG_ARRAY)
                || !tag.contains("Radii", Tag.TAG_INT_ARRAY) || anchors.length != radii.length) index.unsupported = tag.copy();
        else for (int i=0; i<anchors.length; i++) {
            if (radii[i]<16 || radii[i]>64) { index.unsupported = tag.copy(); break; }
            index.add(BlockPos.of(anchors[i]),radii[i]);
        }
        return index;
    }

    private boolean add(BlockPos pos, int radius) {
        var bucket = positions.computeIfAbsent(ChunkPos.asLong(pos), ignored -> new HashMap<>());
        return !Integer.valueOf(radius).equals(bucket.put(pos.immutable(),radius));
    }

    public static void update(ServerLevel level, BlockPos pos, int radius) {
        if (level.dimension() != ThresholdTravel.LEVEL_ZERO) return;
        var index = get(level);
        if (index.unsupported != null) return;
        if (radius>0) {
            if (index.add(pos,radius)) index.setDirty();
        } else {
            long key = ChunkPos.asLong(pos);
            var anchors = index.positions.get(key);
            if (anchors == null || anchors.remove(pos) == null) return;
            if (anchors.isEmpty()) index.positions.remove(key);
            index.setDirty();
        }
    }

    static boolean covers(ServerLevel level, ChunkPos chunk) {
        var index = get(level);
        if (index.unsupported != null) return true;
        for (int x=chunk.x-4; x<=chunk.x+4; x++) for (int z=chunk.z-4; z<=chunk.z+4; z++) {
            var anchors = index.positions.get(ChunkPos.asLong(x,z));
            if (anchors == null) continue;
            for (var entry : anchors.entrySet()) {
                var pos = entry.getKey();
                if (Math.hypot(pos.getX()-chunk.getMiddleBlockX(),pos.getZ()-chunk.getMiddleBlockZ()) < entry.getValue()) return true;
            }
        }
        return false;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (unsupported != null) return unsupported.copy();
        tag.putInt("Version",1);
        var entries = positions.values().stream().flatMap(bucket -> bucket.entrySet().stream()).toList();
        tag.putLongArray("Anchors",entries.stream().mapToLong(entry -> entry.getKey().asLong()).toArray());
        tag.putIntArray("Radii",entries.stream().mapToInt(Map.Entry::getValue).toArray());
        return tag;
    }
}
