/**
 * TileType enum
 * The terrain kinds that make up the game world's grid: RIVER, WALL, GROUND,
 * and BUSH. Each tile in a {@link GameMap} holds exactly one of these values,
 * and the rest of the codebase switches on them for movement, collision, and
 * rendering decisions.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public enum TileType {
    RIVER, WALL, GROUND, BUSH;

    /**
     * True when an entity's hitbox must not pass through this tile's region.
     * Walls are the only solid terrain: RIVER, GROUND and BUSH stay walkable.
     *
     * @return true when this tile blocks movement; false when it is walkable
     */
    public boolean isSolid() {
        return this == WALL;
    }
}