package dev.industrialthreshold.topology;

import java.util.ArrayDeque;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SectorPlanTest {
    @Test void sharedSeams() {
        for (int i = -5000; i < 5000; i++) {
            var plan = new SectorPlan(17, i, -i);
            var east = new SectorPlan(17, i + 1, -i);
            var south = new SectorPlan(17, i, 1-i);
            int eastDoors = 0, southDoors = 0;
            for (int k = 0; k < 8; k++) {
                assertEquals(plan.east(7,k), east.west(0,k));
                assertEquals(plan.south(k,7), south.north(k,0));
                if (plan.east(7,k)) eastDoors++;
                if (plan.south(k,7)) southDoors++;
            }
            assertEquals(1, eastDoors);
            assertEquals(1, southDoors);
        }
    }

    @Test void connectedInParallel() {
        IntStream.range(0,1000).parallel().forEach(i -> {
            var plan = new SectorPlan(4711, i-500, 500-i);
            boolean[] seen = new boolean[64];
            var queue = new ArrayDeque<Integer>();
            queue.add(0);
            while (!queue.isEmpty()) {
                int cell = queue.remove();
                if (seen[cell]) continue;
                seen[cell] = true;
                int x = cell % 8, z = cell / 8;
                if (x > 0 && plan.west(x,z)) queue.add(cell-1);
                if (x < 7 && plan.east(x,z)) queue.add(cell+1);
                if (z > 0 && plan.north(x,z)) queue.add(cell-8);
                if (z < 7 && plan.south(x,z)) queue.add(cell+8);
            }
            for (boolean reachable : seen) assertTrue(reachable);
        });
    }
}
