package dev.industrialthreshold.topology;

public record RoomWeights(int office, int corridor, int partition, int columnHall) {
    public static final RoomWeights DEFAULT = new RoomWeights(70,15,10,5);

    public RoomWeights {
        if (Math.min(Math.min(office,corridor), Math.min(partition,columnHall)) < 0)
            throw new IllegalArgumentException("Room weights must be nonnegative");
        if (office == 0 && corridor == 0 && partition == 0 && columnHall == 0)
            throw new IllegalArgumentException("At least one room template must have positive weight");
    }

    public RoomTemplate select(long key) {
        long corridorEnd = (long)office + corridor;
        long partitionEnd = corridorEnd + partition;
        long roll = Math.floorMod(key, partitionEnd + columnHall);
        if (roll < office) return RoomTemplate.OFFICE;
        if (roll < corridorEnd) return RoomTemplate.CROSS_CORRIDOR;
        if (roll < partitionEnd) return RoomTemplate.PARTITION;
        return RoomTemplate.COLUMN_HALL;
    }
}
