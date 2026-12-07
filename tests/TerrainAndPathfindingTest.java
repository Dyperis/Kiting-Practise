import java.awt.geom.Point2D;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerrainAndPathfindingTest {
    @Test
    void pixelLookupUsesRowAndColumnAndExcludesTheOuterEdges() {
        GameMap map = GameMap.fromText(new String[]{".~#", "B.."});
        int tile = map.getTileSize();

        assertEquals(TileType.GROUND, map.getTileAtPixel(tile - 0.5, 0));
        assertEquals(TileType.RIVER, map.getTileAtPixel(tile, 0));
        assertEquals(TileType.WALL, map.getTileAtPixel(2 * tile, 0));
        assertEquals(TileType.BUSH, map.getTileAtPixel(0, tile));
        assertNull(map.getTileAtPixel(-0.5, 0));
        assertNull(map.getTileAtPixel(0, -0.5));
        assertNull(map.getTileAtPixel(3 * tile, 0));
        assertNull(map.getTileAtPixel(0, 2 * tile));
    }

    @Test
    void mapRejectsUnevenRowsAndUnknownTiles() {
        assertThrows(IllegalArgumentException.class,
                () -> GameMap.fromText(new String[]{"..", "."}));
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> GameMap.fromText(new String[]{".?"}));
        assertEquals("Unknown tile character: '?'", error.getMessage());
    }

    @Test
    void playerCanTouchAWallButOnePixelOfOverlapBlocksMovement() {
        GameMap map = GameMap.fromText(new String[]{".#"});
        Player player = new Player(20.0, 16.0);

        assertEquals(32.0, player.getHitbox().right());
        assertFalse(map.collidesWithSolid(player.getHitbox()));
        player.setPosition(21, 16);
        assertTrue(map.collidesWithSolid(player.getHitbox()));
    }

    @Test
    void aDiagonalCannotCutAcrossAWallCorner() {
        GameMap map = GameMap.fromText(new String[]{".#", ".."});
        List<int[]> path = Pathfinder.findPath(map, 0, 0, 1, 1);

        // The only legal route goes down first, then right.
        assertEquals(3, path.size());
        assertArrayEquals(new int[]{0, 0}, path.get(0));
        assertArrayEquals(new int[]{1, 0}, path.get(1));
        assertArrayEquals(new int[]{1, 1}, path.get(2));
    }

    @Test
    void aStarTakesTheFasterDryRouteAroundARiver() {
        GameMap map = GameMap.fromText(new String[]{".....", ".~~~."});
        List<int[]> path = Pathfinder.findPath(map, 1, 0, 1, 4);

        assertFalse(path.isEmpty());
        assertArrayEquals(new int[]{1, 0}, path.get(0));
        assertArrayEquals(new int[]{1, 4}, path.get(path.size() - 1));
        assertTrue(path.stream().anyMatch(tile -> tile[0] == 0), "route uses the dry bank");
        for (int[] tile : path) {
            assertEquals(TileType.GROUND, map.getTile(tile[0], tile[1]));
        }
    }

    @Test
    void oneTileHighDoorwayFitsPlayerButBlocksTallerMeleeEnemy() {
        GameMap map = GameMap.fromText(new String[]{
            "...#...", "...#...", ".......", "...#...", "...#..."
        });
        Player player = new Player(48.0, 80.0);
        Enemy melee = new Enemy.Melee(48, 80, 160);
        Point2D.Double goal = new Point2D.Double(176, 80);

        List<Point2D.Double> path = Pathfinder.findPath(map, player.getHitbox(), goal.x, goal.y);
        assertFalse(path.isEmpty());
        assertEquals(new Point2D.Double(48, 80), path.get(0));
        assertEquals(goal, path.get(path.size() - 1));
        assertTrue(Pathfinder.findPath(map, melee.getHitbox(), goal.x, goal.y).isEmpty());
    }
}
