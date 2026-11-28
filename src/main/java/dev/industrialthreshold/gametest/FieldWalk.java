package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.worldgen.LevelZeroGenerator;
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
    private int sites;
    private int blocks;

    FieldWalk(GameTestHelper test, ServerPlayer player) {
        this.test = test;
        this.player = player;
        arrival = player.blockPosition();
        plan();
    }

    private void plan() {
        var level = player.serverLevel();
        var start = player.blockPosition();
        BlockPos goal = arrival;
        if (sites < 3) {
            var site = LevelZeroGenerator.plan(level.getChunkSource().randomState(), sites * 64, 0).site();
            goal = new BlockPos(site.x(), 65, site.z());
        }
        var previous = new HashMap<BlockPos, BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        previous.put(start, start);
        queue.add(start);
        while (!queue.isEmpty() && !previous.containsKey(goal)) {
            var pos = queue.removeFirst();
            for (var direction : Direction.Plane.HORIZONTAL) {
                var next = pos.relative(direction);
                if (next.getX() < 0 || next.getX() >= 192 || next.getZ() < 0 || next.getZ() >= 64
                        || previous.containsKey(next) || !level.isEmptyBlock(next) || !level.isEmptyBlock(next.above())
                        || !level.getBlockState(next.below()).isFaceSturdy(level, next.below(), Direction.UP)) continue;
                previous.put(next, pos);
                queue.addLast(next);
            }
        }
        test.assertTrue(previous.containsKey(goal), "no physical route to " + goal);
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
        player.getMainHandItem().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
        test.assertTrue(player.getInventory().countItem(IndustrialThreshold.SAMPLE.get()) == sites + 1, "scanner missed site " + sites);
        sites++;
        plan();
        return false;
    }

    int blocks() { return blocks; }
}
