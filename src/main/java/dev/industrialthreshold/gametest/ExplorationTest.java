package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.ArrayDeque;
import java.util.Arrays;

@PrefixGameTestTemplate(false)
public final class ExplorationTest {
    private static boolean walkable(ServerLevel level, BlockPos feet) {
        var floor = feet.below();
        return level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above())
                && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 600)
    public static void continuousRoute(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        test.assertTrue(level != null, "Level 0 missing");
        class Route {
            BlockPos entry = new BlockPos(4,65,4);
            int steps;
            int sectors;

            void cross() {
                int originX = Math.floorDiv(entry.getX(),64)*64;
                int originZ = Math.floorDiv(entry.getZ(),64)*64;
                Direction exit = sectors < 16 ? Direction.WEST : Direction.NORTH;
                var queue = new ArrayDeque<Integer>();
                int[] distances = new int[4096];
                Arrays.fill(distances,-1);
                int start = (entry.getZ()-originZ)*64 + entry.getX()-originX;
                distances[start] = 0;
                queue.add(start);
                test.assertTrue(walkable(level,entry), "blocked entry " + entry);
                while (!queue.isEmpty()) {
                    int cell = queue.removeFirst();
                    int x = cell % 64, z = cell / 64;
                    var pos = new BlockPos(originX+x,65,originZ+z);
                    for (var direction : Direction.Plane.HORIZONTAL) {
                        int nx = x + direction.getStepX(), nz = z + direction.getStepZ();
                        var next = pos.relative(direction);
                        if (nx < 0 || nx >= 64 || nz < 0 || nz >= 64) {
                            if (direction == exit && walkable(level,next)) {
                                entry = next;
                                steps += distances[cell]+1;
                                sectors++;
                                return;
                            }
                        } else {
                            int index = nz*64+nx;
                            if (distances[index] == -1 && walkable(level,next)) {
                                distances[index] = distances[cell]+1;
                                queue.addLast(index);
                            }
                        }
                    }
                }
                test.fail("no walkable route from " + entry + " towards " + exit);
            }
        }
        var route = new Route();
        test.startSequence().thenExecuteFor(32,route::cross).thenExecute(() -> {
            test.assertTrue(route.sectors == 32 && route.steps >= 2000, "route too short");
            LogUtils.getLogger().info("M1_ROUTE sectors={} steps={} end={}",route.sectors,route.steps,route.entry);
        }).thenSucceed();
    }
}
