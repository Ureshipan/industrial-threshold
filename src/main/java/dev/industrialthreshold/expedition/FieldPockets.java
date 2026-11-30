package dev.industrialthreshold.expedition;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/** One charted refuge per explorer. The spatial index contains positions, never levels or chunk tickets. */
public final class FieldPockets extends SavedData {
    private static final int RADIUS=12;
    private final Map<UUID,BlockPos> homes=new HashMap<>();
    private final Map<Long,Set<UUID>> nearby=new HashMap<>();
    private CompoundTag unsupported;
    static FieldPockets get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(FieldPockets::new,FieldPockets::load),"industrial_threshold_refuges");
    }
    public static boolean reserves(ServerLevel level, ChunkPos area) {
        var pockets = get(level);
        return pockets.unsupported != null || pockets.nearby.containsKey(area.toLong());
    }
    BlockPos home(UUID owner) { return homes.getOrDefault(owner,OriginOperation.POCKET); }
    boolean contains(BlockPos pos) {
        var candidates=nearby.get(ChunkPos.asLong(pos));
        if (candidates==null) return false;
        for (var owner:candidates) if (pos.closerThan(homes.get(owner),RADIUS)) return true;
        return false;
    }
    private void index(UUID owner,BlockPos center,boolean add) {
        for (int x=(center.getX()-RADIUS)>>4;x<=(center.getX()+RADIUS)>>4;x++)
            for (int z=(center.getZ()-RADIUS)>>4;z<=(center.getZ()+RADIUS)>>4;z++) {
                long key=ChunkPos.asLong(x,z);
                if (add) nearby.computeIfAbsent(key,ignored->new HashSet<>()).add(owner);
                else {
                    var owners=nearby.get(key);
                    owners.remove(owner);
                    if (owners.isEmpty()) nearby.remove(key);
                }
            }
    }
    boolean claim(UUID owner,BlockPos center) {
        if (unsupported!=null || center.equals(homes.get(owner))) return false;
        var old=homes.put(owner,center.immutable());
        if (old!=null) index(owner,old,false);
        index(owner,center,true);
        setDirty();
        return true;
    }
    static FieldPockets load(CompoundTag tag,HolderLookup.Provider lookup) {
        var result=new FieldPockets();
        try {
            if (tag.getInt("SchemaVersion")!=1 || !tag.contains("Homes",Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Invalid refuge schema");
            var homes=tag.getCompound("Homes");
            for (String key:homes.getAllKeys()) {
                if (!homes.contains(key,Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid refuge position");
                var owner=UUID.fromString(key);
                var pos=BlockPos.of(homes.getLong(key));
                if (result.homes.putIfAbsent(owner,pos)!=null) throw new IllegalArgumentException("Duplicate refuge owner");
                result.index(owner,pos,true);
            }
            return result;
        } catch (IllegalArgumentException invalid) {
            var locked=new FieldPockets();
            locked.unsupported=tag.copy();
            com.mojang.logging.LogUtils.getLogger().error("Invalid refuge archive. Original data retained.",invalid);
            return locked;
        }
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
        if (unsupported!=null) return unsupported.copy();
        var entries=new CompoundTag();
        homes.forEach((owner,pos)->entries.putLong(owner.toString(),pos.asLong()));
        tag.putInt("SchemaVersion",1);
        tag.put("Homes",entries);
        return tag;
    }
}
