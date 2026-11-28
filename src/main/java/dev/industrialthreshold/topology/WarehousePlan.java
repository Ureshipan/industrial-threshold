package dev.industrialthreshold.topology;

/** Local floor plan for a 64 by 64 warehouse hall. */
public final class WarehousePlan {
    private final boolean[] west = new boolean[8];
    private final boolean[] east = new boolean[8];
    private final boolean[] north = new boolean[8];
    private final boolean[] south = new boolean[8];

    public WarehousePlan(long seed, int sectorX, int sectorZ) {
        var edges = new SectorPlan(seed, sectorX, sectorZ);
        for (int i = 0; i < 8; i++) {
            west[i] = edges.west(0, i);
            east[i] = edges.east(7, i);
            north[i] = edges.north(i, 0);
            south[i] = edges.south(i, 7);
        }
    }

    public boolean solid(int x, int z) {
        if (x == 0 || x == 63) return !opening(z, x == 0 ? west : east);
        if (z == 0 || z == 63) return !opening(x, z == 0 ? north : south);
        return x % 16 == 8 && z % 16 == 8;
    }

    private static boolean opening(int offset, boolean[] edge) {
        int lane = offset % 8;
        return edge[offset / 8] && lane >= 2 && lane <= 5;
    }
}
