package dev.industrialthreshold.worldgen;

import dev.industrialthreshold.core.EnergyConfig;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.reality.StabilityService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = IndustrialThreshold.ID)
public final class OfficeDrift {
    // Identity is the loaded chunk itself. Unwatching/retracking the same instance cannot re-arm it.
    private static final Set<LevelChunk> RELOADED = Collections.newSetFromMap(new WeakHashMap<>());

    private record SendGate(CompletableFuture<Void> ready, long deadline) {}
    private static final Map<LevelChunk, SendGate> SEND_GATES = new HashMap<>();

    @SubscribeEvent public static void loaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !StabilityService.hasField(level)
                || event.isNewChunk() || !(event.getChunk() instanceof LevelChunk chunk)
                || !chunk.hasData(StructureProtection.UNSTABLE_VISIT) || !chunk.getData(StructureProtection.UNSTABLE_VISIT)) return;
        RELOADED.add(chunk);
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || SEND_GATES.isEmpty()) return;
        // The watch event is fired before the entity data from disk is necessarily available.
        // Hold the ordinary first packet for a bounded time and abandon the edit on timeout.
        for (var chunk : java.util.List.copyOf(SEND_GATES.keySet())) {
            if (chunk.getLevel() != level) continue;
            var pos = chunk.getPos();
            var gate = SEND_GATES.get(chunk);
            if (gate == null) continue;
            boolean ready = level.areEntitiesLoaded(pos.toLong());
            if (!ready && level.getGameTime() < gate.deadline()) continue;
            SEND_GATES.remove(chunk);
            var viewers = level.players().stream().filter(player -> player.getChunkTrackingView().contains(pos)).toList();
            try {
                if (ready && !viewers.isEmpty() && level.getChunkSource().getChunkNow(pos.x,pos.z) == chunk)
                    regenerate(level,chunk);
            } finally {
                gate.ready().complete(null);
            }
            // A second player can enter range while getChunkToSend is temporarily unavailable.
            for (var player : viewers) {
                var sender = player.connection.chunkSender;
                if (!sender.isPending(pos.toLong())) {
                    sender.markChunkPendingToSend(chunk);
                    net.neoforged.neoforge.event.EventHooks.fireChunkWatch(player,chunk,level);
                }
            }
        }
    }

    @SubscribeEvent public static void unloaded(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel && event.getChunk() instanceof LevelChunk chunk) {
            RELOADED.remove(chunk);
            var gate = SEND_GATES.remove(chunk);
            if (gate != null) gate.ready().complete(null);
        }
    }

    @SubscribeEvent public static void close(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (var chunk : java.util.List.copyOf(SEND_GATES.keySet()))
            if (chunk.getLevel() == level) SEND_GATES.remove(chunk).ready().complete(null);
    }

    @SubscribeEvent public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !StabilityService.hasField(player.level())) return;
        var p = player.chunkPosition();
        var chunk = player.serverLevel().getChunkSource().getChunkNow(p.x,p.z);
        if (chunk != null) {
            chunk.setData(StructureProtection.RESERVED, true);
            chunk.setUnsaved(true);
        }
    }

    public static void recordField(ServerLevel level, long packed, boolean unstable) {
        var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(packed), ChunkPos.getZ(packed));
        if (chunk == null) return;
        if (unstable == (chunk.hasData(StructureProtection.UNSTABLE_VISIT) && chunk.getData(StructureProtection.UNSTABLE_VISIT))) return;
        if (unstable) chunk.setData(StructureProtection.UNSTABLE_VISIT, true);
        else {
            chunk.removeData(StructureProtection.UNSTABLE_VISIT);
            RELOADED.remove(chunk);
        }
        chunk.setUnsaved(true);
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event) {
        var chunk = event.getChunk();
        if (!RELOADED.remove(chunk)) return;
        var level = event.getLevel();
        long last = chunk.getData(StructureProtection.LAST_SHIFT);
        if (last >= 0 && level.getGameTime()-last < EnergyConfig.RELOAD_INTERVAL.get()*20L
                || level.random.nextDouble() >= EnergyConfig.RELOAD_CHANCE.get()) return;
        var pos = chunk.getPos();
        if (level.areEntitiesLoaded(pos.toLong())) {
            regenerate(level,chunk);
        } else if (SEND_GATES.size() < 16) {
            var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(pos.toLong());
            if (holder == null) return;
            var ready = new CompletableFuture<Void>();
            holder.addSendDependency(ready);
            SEND_GATES.put(chunk,new SendGate(ready,level.getGameTime()+40));
        }
    }

    static boolean regenerate(ServerLevel level, LevelChunk chunk) {
        var area = chunk.getPos();
        var source = level.getChunkSource();
        if (!StabilityService.hasField(level)
                || !chunk.hasData(StructureProtection.UNSTABLE_VISIT) || !chunk.getData(StructureProtection.UNSTABLE_VISIT)
                || chunk.hasData(StructureProtection.RESERVED) || !level.areEntitiesLoaded(area.toLong()) || forced(level,area.toLong())
                || !chunk.getBlockEntitiesPos().isEmpty() || !chunk.getAllStarts().isEmpty() || !chunk.getAllReferences().isEmpty()
                || chunk.hasData(StructureProtection.REBUILT) && !chunk.getData(StructureProtection.REBUILT).isEmpty()) return false;
        int variant = chunk.getData(StructureProtection.OFFICE_LAYOUT);
        var volume = new AABB(area.getMinBlockX(), level.getMinBuildHeight(), area.getMinBlockZ(),
                area.getMaxBlockX()+1, level.getMaxBuildHeight(), area.getMaxBlockZ()+1);
        if (!level.getEntities(null, volume).isEmpty() || OfficeAnchors.covers(level, area)) return false;
        if (!(source.getGenerator() instanceof LevelZeroGenerator offices))
            return LandscapeDrift.regenerate(level,chunk,variant);
        var current = offices.room(source.randomState(), area, variant);
        if (!offices.mayReplan(current, area) || !pristine(chunk,63,70,current::state)) return false;
        int count = dev.industrialthreshold.topology.OfficeBay.LAYOUT_COUNT;
        int start = level.random.nextInt(count-1);
        for (int i=0; i<count-1; i++) {
            int next = (variant+1+(start+i)%(count-1))%count;
            var room = offices.room(source.randomState(), area, next);
            var edits = changedColumns(area, current, room);
            if (edits.isEmpty() || !connected(area,room)) continue;
            for (var base : edits) for (int y=65; y<=68; y++)
                level.setBlock(base.atY(y), room.state(base.getX(),y,base.getZ()), 2);
            chunk.setData(StructureProtection.OFFICE_LAYOUT, next);
            chunk.setData(StructureProtection.LAST_SHIFT, level.getGameTime());
            chunk.setUnsaved(true);
            return true;
        }
        return false;
    }

    private static boolean forced(ServerLevel level, long pos) {
        var tickets = level.getDataStorage().get(net.minecraft.world.level.ForcedChunksSavedData.factory(),
                net.minecraft.world.level.ForcedChunksSavedData.FILE_ID);
        if (tickets == null) return false;
        if (tickets.getChunks().contains(pos)) return true;
        return forced(tickets.getBlockForcedChunks(),pos) || forced(tickets.getEntityForcedChunks(),pos);
    }

    private static boolean forced(net.neoforged.neoforge.common.world.chunk.ForcedChunkManager.TicketTracker<?> tracker, long pos) {
        for (var chunks : tracker.getChunks().values()) if (chunks.contains(pos)) return true;
        for (var chunks : tracker.getTickingChunks().values()) if (chunks.contains(pos)) return true;
        return false;
    }

    private static java.util.List<BlockPos> changedColumns(ChunkPos area, LevelZeroGenerator.Room old,
            LevelZeroGenerator.Room next) {
        var edits = new ArrayList<BlockPos>();
        for (int x=0; x<16; x++) for (int z=0; z<16; z++) {
            int wx = area.getMinBlockX()+x, wz = area.getMinBlockZ()+z;
            if (next.state(wx,65,wz) == old.state(wx,65,wz)) continue;
            // Retain the two-block rim and the existing state at both warehouse door sockets.
            if (x<2 || x>13 || z<2 || z>13 || (z==4 && (x==4 || x==11))) return java.util.List.of();
            edits.add(new BlockPos(wx,65,wz));
        }
        return edits;
    }

    // Walk the actual candidate floor, including the preserved door approaches and sector walls.
    private static boolean connected(ChunkPos area, LevelZeroGenerator.Room room) {
        boolean[] open = new boolean[256];
        int[] queue = new int[256];
        int total = 0;
        for (int i=0; i<256; i++) {
            open[i] = room.state(area.getMinBlockX()+(i&15),65,area.getMinBlockZ()+(i>>4)).isAir();
            if (open[i]) {
                if (total == 0) queue[0] = i;
                total++;
            }
        }
        if (total == 0) return false;
        open[queue[0]] = false;
        int count = 1;
        for (int head=0; head<count; head++) {
            int i = queue[head];
            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                int x = (i&15)+dir.getStepX(), z = (i>>4)+dir.getStepZ();
                if (x<0 || x>=16 || z<0 || z>=16) continue;
                int n = z*16+x;
                if (open[n]) {
                    open[n] = false;
                    queue[count++] = n;
                }
            }
        }
        return count == total;
    }

    static boolean pristine(LevelChunk chunk, int min, int max, LandscapeDrift.Terrain expected) {
        var area = chunk.getPos();
        for (int index=0; index<chunk.getSectionsCount(); index++) {
            var section = chunk.getSection(index);
            int bottom = chunk.getSectionYFromSectionIndex(index)*16;
            if (bottom>max || bottom+15<min) {
                if (!section.hasOnlyAir()) return false;
                continue;
            }
            for (int x=0; x<16; x++) for (int z=0; z<16; z++) for (int y=0; y<16; y++)
                if (section.getBlockState(x,y,z) != expected.state(area.getMinBlockX()+x,bottom+y,area.getMinBlockZ()+z)) return false;
        }
        return true;
    }
}
