package dev.industrialthreshold.topology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WarehousePlanTest {
    @Test void fourBlockFreightDoorsMatchAcrossSignedCoordinates() {
        for (int s = -60; s <= 60; s++) {
            var hall = new WarehousePlan(175001, s, -s);
            var east = new WarehousePlan(175001, s + 1, -s);
            var south = new WarehousePlan(175001, s, 1 - s);
            int alongX = 0, alongZ = 0;
            for (int k = 0; k < 64; k++) {
                assertEquals(hall.solid(63, k), east.solid(0, k));
                assertEquals(hall.solid(k, 63), south.solid(k, 0));
                if (!hall.solid(63, k)) alongX++;
                if (!hall.solid(k, 63)) alongZ++;
            }
            assertEquals(4, alongX);
            assertEquals(4, alongZ);
        }
    }
}
