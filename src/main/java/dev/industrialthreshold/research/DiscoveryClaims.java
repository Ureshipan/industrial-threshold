package dev.industrialthreshold.research;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class DiscoveryClaims extends SavedData {
    private final LongOpenHashSet sectors = new LongOpenHashSet();
    private CompoundTag unsupported;

    static DiscoveryClaims get(ServerLevel level) {
        var data = level.getServer().overworld().getDataStorage();
        return data.computeIfAbsent(new Factory<>(DiscoveryClaims::new, DiscoveryClaims::load), "industrial_threshold_discoveries");
    }

    private static DiscoveryClaims load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new DiscoveryClaims();
        if (tag.getInt("SchemaVersion") == 1 && tag.contains("Sectors", Tag.TAG_LONG_ARRAY)) {
            for (long sector : tag.getLongArray("Sectors")) data.sectors.add(sector);
        } else {
            data.unsupported = tag.copy();
            com.mojang.logging.LogUtils.getLogger().error("Unsupported discovery save format. Sampling disabled for this world.");
        }
        return data;
    }

    boolean available() { return unsupported == null; }
    boolean contains(long sector) { return sectors.contains(sector); }
    void record(long sector) {
        if (unsupported != null) throw new IllegalStateException("Unsupported discovery save format");
        if (sectors.add(sector)) setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (unsupported != null) return unsupported.copy();
        tag.putInt("SchemaVersion", 1);
        tag.putLongArray("Sectors", sectors.toLongArray());
        return tag;
    }
}
