public enum TileType {
    RIVER, WALL, GROUND, BUSH;

    /*
     * True when an entity's hitbox must not pass through this tile's region.
     * Walls are the only solid terrain: RIVER, GROUND and BUSH stay walkable.
     */
    public boolean isSolid() {
        return this == WALL;
    }
}