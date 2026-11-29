package dev.industrialthreshold.expedition;

import dev.industrialthreshold.core.IndustrialThreshold;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class HomePowerChunks {
    static final String POWER_SITE = "industrial_threshold:home_power_site";
    private static final WeakHashMap<MinecraftServer, Set<ChunkPos>> ACTIVE = new WeakHashMap<>();
    public static final TicketController TICKETS = new TicketController(
            ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "home_power"),
            (level, helper) -> Set.copyOf(helper.getBlockTickets().keySet()).forEach(helper::removeAllTickets));

    private HomePowerChunks() {}

    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() % 20 == 0) refresh(server);
    }

    static void refresh(MinecraftServer server) {
        var wanted = new HashSet<ChunkPos>();
        for (var player : server.getPlayerList().getPlayers()) {
            var dimension = player.level().dimension();
            if (!player.isAlive() || (dimension != ThresholdTravel.LEVEL_ZERO && dimension != ThresholdTravel.LEVEL_ONE
                    && dimension != OriginOperation.ORIGIN && DeepSurvey.of(dimension) == null)) continue;
            var data = player.getPersistentData();
            if (!data.contains(ThresholdTravel.HOME_GATE, Tag.TAG_LONG)) continue;
            addSite(wanted, BlockPos.of(data.getLong(ThresholdTravel.HOME_GATE)));
            if (data.contains(POWER_SITE, Tag.TAG_LONG)) addSite(wanted, BlockPos.of(data.getLong(POWER_SITE)));
        }
        var previous = ACTIVE.getOrDefault(server, Set.of());
        var home = server.overworld();
        for (var chunk : wanted) if (!previous.contains(chunk)) ticket(home, chunk, true);
        for (var chunk : previous) if (!wanted.contains(chunk)) ticket(home, chunk, false);
        if (wanted.isEmpty()) ACTIVE.remove(server);
        else ACTIVE.put(server, wanted);
    }

    private static void addSite(Set<ChunkPos> chunks, BlockPos pos) {
        var center = new ChunkPos(pos);
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) chunks.add(new ChunkPos(center.x + x, center.z + z));
    }

    private static void ticket(ServerLevel home, ChunkPos chunk, boolean add) {
        TICKETS.forceChunk(home, chunk.getWorldPosition(), chunk.x, chunk.z, add, true);
    }
}
