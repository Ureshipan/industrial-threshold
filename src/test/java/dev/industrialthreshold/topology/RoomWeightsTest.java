package dev.industrialthreshold.topology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RoomWeightsTest {
    @Test void defaultIntervalsMatchVersionOne() {
        for (long key = -200; key <= 200; key++) {
            long roll = Math.floorMod(key, 100);
            RoomTemplate expected = roll < 70 ? RoomTemplate.OFFICE : roll < 85 ? RoomTemplate.CROSS_CORRIDOR
                    : roll < 95 ? RoomTemplate.PARTITION : RoomTemplate.COLUMN_HALL;
            assertEquals(expected, RoomWeights.DEFAULT.select(key));
        }
    }

    @Test void zeroWeightsAndLargeTotals() {
        var onlyColumns = new RoomWeights(0,0,0,Integer.MAX_VALUE);
        assertEquals(RoomTemplate.COLUMN_HALL, onlyColumns.select(Long.MIN_VALUE));
        var large = new RoomWeights(Integer.MAX_VALUE, Integer.MAX_VALUE, 1, 0);
        assertEquals(RoomTemplate.PARTITION, large.select(2L * Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new RoomWeights(0,0,0,0));
        assertThrows(IllegalArgumentException.class, () -> new RoomWeights(-1,3,4,5));
    }
}
