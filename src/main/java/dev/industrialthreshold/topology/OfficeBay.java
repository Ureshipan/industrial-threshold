package dev.industrialthreshold.topology;

/** A freestanding partition in a sixteen-block bay, with circulation around both ends. */
public record OfficeBay(int turn, int offset, int length, int wing, RoomTemplate kind, boolean landmark) {
    public static OfficeBay at(SectorPlan sector, int x, int z, RoomWeights weights) {
        long key = sector.detail(x >> 4, z >> 4);
        return new OfficeBay((int) key & 3, 3 + (int)(key >>> 2 & 3), 7 + (int)(key >>> 4 & 3),
                2 + (int)(key >>> 6 & 3), weights.select(key >>> 9), (key >>> 32 & 15) == 0);
    }

    public boolean solid(int x, int z) {
        int a = x & 15, b = z & 15;
        int u = switch (turn) { case 1 -> b; case 2 -> 15-a; case 3 -> 15-b; default -> a; };
        int v = switch (turn) { case 1 -> 15-a; case 2 -> 15-b; case 3 -> a; default -> b; };
        // Keep scanner sites, the entry point and their immediate approaches open.
        if ((x & 7) == 4 && (z & 7) == 4) return false;
        return switch (kind) {
            case COLUMN_HALL -> (u == 5 || u == 11) && (v == 5 || v == 11);
            case CROSS_CORRIDOR -> u == offset && v >= 3 && v < length || u == 12 && v >= 8 && v <= 12;
            case PARTITION -> v == offset && u >= 2 && u <= length;
            case OFFICE -> u == offset && v >= 2 && v <= length
                    || v == length && u >= offset && u <= offset + wing;
        };
    }
}
