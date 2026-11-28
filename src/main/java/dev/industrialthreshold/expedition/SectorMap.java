package dev.industrialthreshold.expedition;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;

final class SectorMap {
    private static final int LIMIT = 256;
    private static final int RADIUS = 2;

    private SectorMap() {}

    static void record(CompoundTag archive, boolean warehouse, long sector) {
        String key = warehouse ? "WarehouseMap" : "OfficeMap";
        if (!archive.contains(key)) {
            var history = archive.getList("Route", Tag.TAG_COMPOUND);
            for (var tag : history) {
                var entry = (CompoundTag)tag;
                if (entry.getBoolean("Warehouse") == warehouse) remember(archive, key, entry.getLong("Sector"));
            }
        }
        remember(archive, key, sector);
    }

    private static void remember(CompoundTag archive, String key, long address) {
        long[] known = archive.getLongArray(key);
        if (known.length > 0 && known[known.length - 1] == address) return;
        int start = Math.max(0, known.length - LIMIT);
        for (int i = start; i < known.length; i++) {
            if (known[i] == address) {
                System.arraycopy(known, i + 1, known, i, known.length - i - 1);
                known[known.length - 1] = address;
                archive.putLongArray(key, Arrays.copyOfRange(known, start, known.length));
                return;
            }
        }
        long[] next = Arrays.copyOfRange(known, Math.max(0, known.length - LIMIT + 1), known.length + 1);
        next[next.length - 1] = address;
        archive.putLongArray(key, next);
    }

    static Component page(CompoundTag archive, boolean warehouse, long center) {
        long[] known = archive.getLongArray(warehouse ? "WarehouseMap" : "OfficeMap");
        var page = Component.translatable(warehouse ? "journal.industrial_threshold.map_warehouse" : "journal.industrial_threshold.map_office");
        var grid = new StringBuilder("\n\n");
        for (int z = -RADIUS; z <= RADIUS; z++) {
            for (int x = -RADIUS; x <= RADIUS; x++) {
                long address = ChunkPos.asLong(ChunkPos.getX(center) + x, ChunkPos.getZ(center) + z);
                boolean visited = false;
                for (long sector : known) if (sector == address) { visited = true; break; }
                grid.append(address == center ? 'X' : visited ? '+' : '?').append(' ');
            }
            grid.append('\n');
        }
        return page.append(Component.literal(grid.toString()))
                .append(Component.translatable("journal.industrial_threshold.map_legend"));
    }
}
