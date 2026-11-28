package dev.industrialthreshold.research;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class DiscoveryClaims extends SavedData {
    private final LongOpenHashSet sectors = new LongOpenHashSet();
    private final LongOpenHashSet spent = new LongOpenHashSet();
    private final Map<String, String> completed = new HashMap<>();
    private final Map<java.util.UUID, Long> evacuations = new HashMap<>();
    private CompoundTag unsupported;

    public static DiscoveryClaims get(ServerLevel level) {
        var data = level.getServer().overworld().getDataStorage();
        return data.computeIfAbsent(new Factory<>(DiscoveryClaims::new, DiscoveryClaims::load), "industrial_threshold_discoveries");
    }

    static DiscoveryClaims load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new DiscoveryClaims();
        int schema = tag.getInt("SchemaVersion");
        if ((schema == 1 || schema == 2) && tag.contains("Sectors", Tag.TAG_LONG_ARRAY)
                && (schema == 1 || (tag.contains("Spent", Tag.TAG_LONG_ARRAY) && tag.contains("Completed", Tag.TAG_COMPOUND)))) {
            for (long sector : tag.getLongArray("Sectors")) data.sectors.add(sector);
            if (schema == 2) {
                for (long sector : tag.getLongArray("Spent")) data.spent.add(sector);
                var results = tag.getCompound("Completed");
                for (String id : results.getAllKeys()) {
                    if (!results.contains(id, Tag.TAG_STRING) || net.minecraft.resources.ResourceLocation.tryParse(id) == null
                            || net.minecraft.resources.ResourceLocation.tryParse(results.getString(id)) == null) {
                        return unsupported(tag);
                    }
                    data.completed.put(id, results.getString(id));
                }
                if (!data.sectors.containsAll(data.spent) || !tag.contains("Evacuations", Tag.TAG_COMPOUND)) return unsupported(tag);
                var counters = tag.getCompound("Evacuations");
                for (String key : counters.getAllKeys()) {
                    if (!counters.contains(key, Tag.TAG_LONG) || counters.getLong(key) <= 0) return unsupported(tag);
                    try {
                        data.evacuations.put(java.util.UUID.fromString(key), counters.getLong(key));
                    } catch (IllegalArgumentException invalidPlayer) {
                        return unsupported(tag);
                    }
                }
            }
        } else {
            return unsupported(tag);
        }
        return data;
    }

    private static DiscoveryClaims unsupported(CompoundTag tag) {
        var data = new DiscoveryClaims();
        data.unsupported = tag.copy();
        com.mojang.logging.LogUtils.getLogger().error("Invalid expedition archive. Sampling and research disabled for this world.");
        return data;
    }

    public boolean eligible(ResearchDefinition definition) {
        return available() && java.util.Arrays.stream(dev.industrialthreshold.expedition.DeepSurvey.values()).filter(site -> unlocked("industrial_threshold:signature_"+site.number)).count() >= definition.signatures() && !completed.containsKey(definition.id()) && completed.keySet().containsAll(definition.prerequisites());
    }

    public boolean reserve(ResearchDefinition definition, Set<Long> addresses) {
        if (!eligible(definition) || !sectors.containsAll(addresses) || addresses.stream().anyMatch(spent::contains)) return false;
        spent.addAll(addresses);
        setDirty();
        return true;
    }

    public boolean complete(String id, String unlock) {
        if (!available() || completed.putIfAbsent(id, unlock) != null) return false;
        setDirty();
        return true;
    }

    public long evacuationCount(java.util.UUID player) { return evacuations.getOrDefault(player, 0L); }

    public void onEvacuation(java.util.UUID player) {
        if (!available()) return;
        evacuations.merge(player, 1L, Math::addExact);
        setDirty();
    }

    public boolean finished(String id) { return completed.containsKey(id); }

    public boolean unlocked(String effect) { return completed.containsValue(effect); }

    public boolean usable(long address) { return available() && sectors.contains(address) && !spent.contains(address); }

    public boolean available() { return unsupported == null; }
    boolean contains(long sector) { return sectors.contains(sector); }
    void record(long sector) {
        if (unsupported != null) throw new IllegalStateException("Unsupported discovery save format");
        if (sectors.add(sector)) setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (unsupported != null) return unsupported.copy();
        tag.putInt("SchemaVersion", 2);
        var counters = new CompoundTag();
        evacuations.forEach((player, count) -> counters.putLong(player.toString(), count));
        tag.put("Evacuations", counters);
        tag.putLongArray("Spent", spent.toLongArray());
        var results = new CompoundTag();
        completed.forEach(results::putString);
        tag.put("Completed", results);
        tag.putLongArray("Sectors", sectors.toLongArray());
        return tag;
    }
}
