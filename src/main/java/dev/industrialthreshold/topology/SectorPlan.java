package dev.industrialthreshold.topology;

/** Level 0, region 0, floor 0, generation version 1. Each sector contains 8x8 rooms. */
public record SectorPlan(long seed, int sectorX, int sectorZ) {
    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    private long hash(long x, long z, long domain) {
        return mix(mix(mix(seed ^ domain) ^ x) ^ z);
    }

    long detail(int bayX, int bayZ) { return hash(bayX, bayZ, 71); }

    private long room(int x, int z) {
        return hash(8L * sectorX + x, 8L * sectorZ + z, 1);
    }

    public RoomTemplate template(int roomX, int roomZ) {
        return template(roomX,roomZ,RoomWeights.DEFAULT);
    }

    public RoomTemplate template(int roomX, int roomZ, RoomWeights weights) {
        return weights.select(hash(8L * sectorX + roomX, 8L * sectorZ + roomZ, 4));
    }

    public enum Discovery {
        SIGNAL("signal"), RECURRING_ROOM("recurring_room"), PHASE_TRACE("phase_trace");

        public final String path;
        Discovery(String path) { this.path = path; }
    }

    public record Site(Discovery discovery, int x, int z) {}

    public Site site() {
        long placement = hash(sectorX, sectorZ, 5);
        int x = sectorX * 64 + (int)(placement & 7) * 8 + 4;
        int z = sectorZ * 64 + (int)((placement >>> 3) & 7) * 8 + 4;
        // Three successive sectors on either axis contain all three kinds.
        int index = Math.floorMod((long)sectorX - sectorZ + Math.floorMod(seed, 3), 3);
        return new Site(Discovery.values()[index], x, z);
    }

    // Every non-root room links to a predecessor. Separate bits add loops.
    public boolean west(int x, int z) {
        if (x == 0) return z == (hash(sectorX, sectorZ, 2) & 7);
        long key = room(x,z);
        return z == 0 || (key & 1) == 0 || (key & 14) == 0;
    }

    public boolean north(int x, int z) {
        if (z == 0) return x == (hash(sectorX, sectorZ, 3) & 7);
        long key = room(x,z);
        return x == 0 || (key & 1) != 0 || (key & 112) == 0;
    }

    public boolean east(int x, int z) {
        return x == 7 ? z == (hash((long)sectorX + 1, sectorZ, 2) & 7) : west(x+1,z);
    }

    public boolean south(int x, int z) {
        return z == 7 ? x == (hash(sectorX, (long)sectorZ + 1, 3) & 7) : north(x,z+1);
    }
}
