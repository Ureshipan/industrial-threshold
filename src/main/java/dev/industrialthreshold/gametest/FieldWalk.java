package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.HashSet;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import java.util.ArrayDeque;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** Test pilot following a walkable path through three adjacent, generated sectors. */
final class FieldWalk {
    private final GameTestHelper test;
    private final ServerPlayer player;
    private final BlockPos arrival;
    private final ArrayDeque<BlockPos> path = new ArrayDeque<>();
    private final HashSet<BlockPos> candidates = new HashSet<>();
    private boolean awaitingReading;
    private int scans;
    private int sites;
    private int blocks;

    FieldWalk(GameTestHelper test, ServerPlayer player) {
        this.test = test;
        this.player = player;
        arrival = player.blockPosition();
        seedRooms();
        plan();
    }

    private void seedRooms() {
        candidates.clear();
        if (sites == 3) return;
        for (int x = 4; x < 64; x += 8) {
            for (int z = 4; z < 64; z += 8) candidates.add(new BlockPos(sites * 64 + x, 65, z));
        }
    }

    private void plan() {
        var level = player.serverLevel();
        var start = player.blockPosition();
        BlockPos goal = null;
        var previous = new HashMap<BlockPos, BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        previous.put(start, start);
        queue.add(start);
        while (!queue.isEmpty()) {
            var pos = queue.removeFirst();
            if (sites == 3 ? pos.equals(arrival) : candidates.contains(pos)) {
                goal = pos;
                break;
            }
            for (var direction : Direction.Plane.HORIZONTAL) {
                var next = pos.relative(direction);
                if (next.getX() < 0 || next.getX() >= 192 || next.getZ() < 0 || next.getZ() >= 64
                        || previous.containsKey(next) || !level.isEmptyBlock(next) || !level.isEmptyBlock(next.above())
                        || !level.getBlockState(next.below()).isFaceSturdy(level, next.below(), Direction.UP)) continue;
                previous.put(next, pos);
                queue.addLast(next);
            }
        }
        test.assertTrue(goal != null, "no reachable room among " + candidates.size() + " candidates in sector " + sites);
        for (var pos = goal; !pos.equals(start); pos = previous.get(pos)) path.addFirst(pos);
    }

    boolean tick() {
        // The embedded connection is outside the server connection list. Advance its vanilla player tick.
        player.connection.tick();
        if (!path.isEmpty()) {
            var dest = Vec3.atBottomCenterOf(path.getFirst());
            var delta = dest.subtract(player.position());
            test.assertTrue(Math.abs(delta.y) < .01, "left the floor while walking");
            player.move(MoverType.PLAYER, delta.scale(Math.min(1, .20 / Math.max(.001, delta.length()))));
            if (player.position().distanceToSqr(dest) < .00001) {
                path.removeFirst();
                blocks++;
            }
            return false;
        }
        if (sites == 3) return true;
        if (!awaitingReading) {
            if (player.getCooldowns().isOnCooldown(IndustrialThreshold.SCANNER.get())) return false;
            player.getMainHandItem().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
            awaitingReading = true;
        }
        var channel = (EmbeddedChannel) player.connection.getConnection().channel();
        channel.runPendingTasks();
        channel.flushOutbound();
        String reading = "";
        for (Object packet; (packet = channel.readOutbound()) != null;) {
            if (packet instanceof ClientboundSystemChatPacket chat && chat.overlay()
                    && chat.content().getContents() instanceof TranslatableContents label
                    && label.getKey().startsWith("scanner.industrial_threshold.")) reading = label.getKey();
            if (packet instanceof net.minecraft.network.protocol.common.ClientboundKeepAlivePacket keep)
                player.connection.handleKeepAlive(new net.minecraft.network.protocol.common.ServerboundKeepAlivePacket(keep.getId()));
            ReferenceCountUtil.release(packet);
        }
        if (reading.isEmpty()) return false;
        awaitingReading = false;
        scans++;
        var here = player.blockPosition();
        switch (reading) {
            case "scanner.industrial_threshold.quiet" -> candidates.removeIf(room -> room.distSqr(here) <= 24 * 24);
            case "scanner.industrial_threshold.weak" -> candidates.removeIf(room -> room.equals(here) || room.distSqr(here) > 24 * 24);
            case "scanner.industrial_threshold.collected" -> {
                test.assertTrue(player.getInventory().countItem(IndustrialThreshold.SAMPLE.get()) == sites + 1, "missing sample");
                sites++;
                seedRooms();
            }
            default -> test.fail("unexpected scanner reading at room center: " + reading);
        }
        plan();
        return false;
    }

    int scans() { return scans; }
    int blocks() { return blocks; }
}
