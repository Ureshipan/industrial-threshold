package dev.industrialthreshold.topology;

/** Interior of an eight-block module. The two central axes connect its four potential doors. */
public enum RoomTemplate {
    OFFICE, CROSS_CORRIDOR, PARTITION, COLUMN_HALL;

    public boolean solid(int x, int z) {
        if (x < 1 || x > 6 || z < 1 || z > 6) return false;
        return switch (this) {
            case OFFICE -> false;
            case CROSS_CORRIDOR -> (x < 3 || x > 4) && (z < 3 || z > 4);
            case PARTITION -> x == 2 && z < 3;
            case COLUMN_HALL -> (x == 2 || x == 5) && (z == 2 || z == 5);
        };
    }
}
