package dev.industrialthreshold.gametest;

import java.util.ArrayDeque;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** Finds a route in generated blocks and exercises vanilla collision along each step. */
final class WarehouseWalk {
    private final GameTestHelper test;
    private final ServerPlayer player;
    private final ArrayDeque<BlockPos> outward = new ArrayDeque<>();
    private final ArrayDeque<BlockPos> homeward = new ArrayDeque<>();
    private final int length;

    WarehouseWalk(GameTestHelper test, ServerPlayer player, BlockPos destination) {
        this.test = test;
        this.player = player;
        var level = player.serverLevel();
        var start = player.blockPosition();
        int minX = (Math.min(start.getX(), destination.getX()) >> 6) << 6;
        int maxX = Math.max(start.getX(), destination.getX()) | 63;
        int minZ = (Math.min(start.getZ(), destination.getZ()) >> 6) << 6;
        int maxZ = Math.max(start.getZ(), destination.getZ()) | 63;
        var queue = new ArrayDeque<BlockPos>();
        var previous = new HashMap<BlockPos, BlockPos>();
        queue.add(start);
        previous.put(start, start);
        while (!queue.isEmpty() && !previous.containsKey(destination)) {
            var current = queue.removeFirst();
            for (var direction : Direction.Plane.HORIZONTAL) {
                var next = current.relative(direction);
                if (next.getX() < minX || next.getX() > maxX || next.getZ() < minZ || next.getZ() > maxZ
                        || previous.containsKey(next) || !level.isEmptyBlock(next) || !level.isEmptyBlock(next.above())
                        || !level.getBlockState(next.below()).isFaceSturdy(level, next.below(), Direction.UP)) continue;
                previous.put(next, current);
                queue.addLast(next);
            }
        }
        test.assertTrue(previous.containsKey(destination), "warehouse survey target is unreachable from " + start + ": " + destination);
        for (var pos = destination; !pos.equals(start); pos = previous.get(pos)) {
            outward.addFirst(pos);
            homeward.addLast(previous.get(pos));
        }
        length = outward.size();
    }

    int length() { return length; }

    void step(boolean returning) {
        var path = returning ? homeward : outward;
        for (int i = 0; i < 4 && !path.isEmpty(); i++) {
            var next = Vec3.atBottomCenterOf(path.getFirst());
            player.move(MoverType.PLAYER, next.subtract(player.position()));
            test.assertTrue(player.position().distanceToSqr(next) < .00001, "collision blocked warehouse walk at " + next);
            path.removeFirst();
        }
        test.assertTrue(path.isEmpty(), "walking warehouse route");
    }
}
