package dev.industrialthreshold.expedition;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

final class DoorObservations {
    private static final String KEY = "DoorObservations";
    private static final int LIMIT = 16;
    private static final long STALE_AFTER = 24000;

    private DoorObservations() {}

    static void record(CompoundTag archive, BlockPos from, BlockPos landing, boolean fromWarehouse, long tick) {
        var entries = archive.getList(KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.getCompound(i);
            if (entry.getLong("Door") == from.asLong() && entry.getBoolean("FromWarehouse") == fromWarehouse) {
                entries.remove(i);
                break;
            }
        }
        while (entries.size() >= LIMIT) entries.remove(0);
        var current = new CompoundTag();
        current.putLong("Door", from.asLong());
        current.putLong("Landing", landing.asLong());
        current.putBoolean("FromWarehouse", fromWarehouse);
        current.putLong("Tick", tick);
        entries.add(current);
        archive.put(KEY, entries);
    }

    static void obstructed(ServerPlayer player, BlockPos door, boolean fromWarehouse) {
        var entries = ExpeditionJournal.data(player).getList(KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.getCompound(i);
            if (entry.getLong("Door") == door.asLong() && entry.getBoolean("FromWarehouse") == fromWarehouse) {
                entry.putBoolean("Obstructed", true);
                return;
            }
        }
    }

    static void pages(ServerPlayer player, CompoundTag archive, List<Component> pages) {
        var entries = archive.getList(KEY, Tag.TAG_COMPOUND);
        for (int i = entries.size() - 1; i >= 0; i--) {
            var entry = entries.getCompound(i);
            boolean warehouse = entry.getBoolean("FromWarehouse");
            var door = BlockPos.of(entry.getLong("Door"));
            var landing = BlockPos.of(entry.getLong("Landing"));
            if (player.level().dimension() == (warehouse ? ThresholdTravel.LEVEL_ONE : ThresholdTravel.LEVEL_ZERO)
                    && player.canInteractWithBlock(door, 0) && !player.level().getBlockState(door).is(Blocks.IRON_DOOR))
                entry.putBoolean("Missing", true);
            long tick = entry.getLong("Tick");
            var page = Component.translatable(warehouse ? "journal.industrial_threshold.door_to_offices" : "journal.industrial_threshold.door_to_warehouses")
                    .append("\n\n").append(player.level().dimension() == (warehouse ? ThresholdTravel.LEVEL_ONE : ThresholdTravel.LEVEL_ZERO)
                            ? Component.translatable("journal.industrial_threshold.door_at", FieldBearing.toward(player, door.getX(), door.getZ()))
                            : player.level().dimension() == (warehouse ? ThresholdTravel.LEVEL_ZERO : ThresholdTravel.LEVEL_ONE)
                            ? Component.translatable("journal.industrial_threshold.landed_at", FieldBearing.toward(player, landing.getX(), landing.getZ()))
                            : Component.translatable("bearing.it.offsite"))
                    .append("\n\n").append(Component.translatable("journal.industrial_threshold.tick", tick));
            if (entry.getBoolean("Obstructed"))
                page.append("\n").append(Component.translatable("door.industrial_threshold.obstructed"));
            else if (entry.getBoolean("Missing") || player.level().getGameTime() - tick >= STALE_AFTER)
                page.append("\n").append(Component.translatable("journal.industrial_threshold.door_stale"));
            pages.add(page);
        }
    }
}
