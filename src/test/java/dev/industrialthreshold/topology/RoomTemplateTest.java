package dev.industrialthreshold.topology;

import java.util.ArrayDeque;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RoomTemplateTest {
    @Test void allWalkableTilesReachTheDoorways() {
        for (RoomTemplate template : RoomTemplate.values()) {
            boolean[][] seen = new boolean[8][8];
            var open = new ArrayDeque<Integer>();
            open.add(3 * 8 + 3);
            while (!open.isEmpty()) {
                int cell = open.remove(), x = cell % 8, z = cell / 8;
                if (x < 1 || x > 6 || z < 1 || z > 6 || seen[x][z] || template.solid(x,z)) continue;
                seen[x][z] = true;
                open.add(cell-1);
                open.add(cell+1);
                open.add(cell-8);
                open.add(cell+8);
            }
            for (int x=1; x<=6; x++) for (int z=1; z<=6; z++) {
                assertEquals(!template.solid(x,z), seen[x][z], template.name());
                if (x==3 || x==4 || z==3 || z==4) assertTrue(seen[x][z]);
            }
        }
    }
}
