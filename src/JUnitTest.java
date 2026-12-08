import java.awt.geom.Point2D;
import java.util.List;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JUnitTest
 * The single test file for this project. Covers Hitbox geometry, GameMap
 * text loading / pixel lookup / solid collision, the river half-speed
 * movement rule (via Game + Player, headless: no Swing, no GamePanel),
 * Pathfinder routing rules, and PathFollower waypoint following.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class JUnitTest {

    // Edges are derived from center +/- half-extents.
    @Test
    void edgesAreDerivedFromCenterAndHalfExtents() {
        Hitbox b = new Hitbox(10, 20, 30, 40);
        assertEquals(-5, b.left());
        assertEquals(25, b.right());
        assertEquals(0, b.top());
        assertEquals(40, b.bottom());
    }

    // Genuine intersection of positive area.
    @Test
    void overlapsWithPositiveArea() {
        Hitbox a = new Hitbox(0, 0, 10, 10);
        // Centers 8 apart with half-widths 5+5=10 => 2px of overlap.
        Hitbox b = new Hitbox(8, 0, 10, 10);
        assertTrue(a.overlaps(b));
        assertTrue(b.overlaps(a), "overlaps must be symmetric");
        assertTrue(a.overlaps(a), "a box overlaps itself");
    }

    // Containment: small box fully inside big box still overlaps.
    @Test
    void containmentCountsAsOverlap() {
        Hitbox big = new Hitbox(0, 0, 20, 20);
        Hitbox small = new Hitbox(1, 1, 2, 2);
        assertTrue(big.overlaps(small));
        assertTrue(small.overlaps(big));
    }

    @Test
    void disjointBoxesDoNotOverlap() {
        Hitbox a = new Hitbox(0, 0, 10, 10);
        Hitbox far = new Hitbox(50, 0, 10, 10);
        assertFalse(a.overlaps(far));
    }

    // Touching along an edge or only at a corner must NOT count as overlapping.
    @Test
    void touchingIsNotOverlap() {
        Hitbox a = new Hitbox(0, 0, 10, 10); // right=5, bottom=5

        // Sharing a vertical edge (a.right == b.left).
        Hitbox right = new Hitbox(10, 0, 10, 10); // left=5
        assertFalse(a.overlaps(right), "shared vertical edge");

        // Sharing a horizontal edge (a.bottom == c.top).
        Hitbox below = new Hitbox(0, 10, 10, 10); // top=5
        assertFalse(a.overlaps(below), "shared horizontal edge");

        // Meeting only at a corner (a.right==d.left and a.bottom==d.top).
        Hitbox corner = new Hitbox(10, 10, 10, 10); // left=5, top=5
        assertFalse(a.overlaps(corner), "shared corner");
    }

    // tileCols: exact-boundary right edge must not pull in the next column.
    @Test
    void tileColsExactBoundary() {
        // left=64, right=96 with tileSize=32 => exactly column 2 only.
        Hitbox b = new Hitbox(80, 0, 32, 10);
        assertArrayEquals(new int[] { 2 }, b.tileCols(32));
        // firstCol/lastCol agree with the array bounds.
        assertEquals(2, b.firstCol(32));
        assertEquals(2, b.lastCol(32));
    }

    @Test
    void tileColsStraddle() {
        // left=80, right=112 straddles columns 2 and 3.
        Hitbox s = new Hitbox(96, 0, 32, 10);
        assertArrayEquals(new int[] { 2, 3 }, s.tileCols(32));
    }

    // tileRows: same boundary rule on the vertical axis.
    @Test
    void tileRowsTwoRows() {
        // top=64, bottom=128 => rows 2 and 3; boundary 128 must NOT add row 4.
        Hitbox b = new Hitbox(0, 96, 10, 64);
        assertArrayEquals(new int[] { 2, 3 }, b.tileRows(32));
    }

    @Test
    void tileRowsExactBoundary() {
        // top=64, bottom=96 => exactly row 2.
        Hitbox one = new Hitbox(0, 80, 10, 32);
        assertArrayEquals(new int[] { 2 }, one.tileRows(32));
    }

    // A box sitting strictly inside a single tile covers exactly that tile.
    @Test
    void singleTileInside() {
        // Entire box within col 3 / row 3 (x 96..128, y 96..128).
        Hitbox b = new Hitbox(104, 104, 8, 8);
        assertArrayEquals(new int[] { 3 }, b.tileCols(32));
        assertArrayEquals(new int[] { 3 }, b.tileRows(32));
    }

    
    @Test
    void negativeCoordinates() {
        Hitbox a = new Hitbox(0, 0, 10, 10);
        assertArrayEquals(new int[]{-1, 0}, a.tileCols(32));
    }

    // ---- GameMap: fromText loads each shipped map at its 44 x 24 size. ----

    @Test
    void fromTextLoadsMap01As44By24() {
        GameMap map = GameMap.fromText(Maps.MAP_01);
        assertEquals(24, map.getRows(), "MAP_01 row count");
        assertEquals(44, map.getCols(), "MAP_01 column count");
    }

    @Test
    void fromTextLoadsMap02As44By24() {
        GameMap map = GameMap.fromText(Maps.MAP_02);
        assertEquals(24, map.getRows(), "MAP_02 row count");
        assertEquals(44, map.getCols(), "MAP_02 column count");
    }

    @Test
    void fromTextLoadsMap03As44By24() {
        GameMap map = GameMap.fromText(Maps.MAP_03);
        assertEquals(24, map.getRows(), "MAP_03 row count");
        assertEquals(44, map.getCols(), "MAP_03 column count");
    }

    // ---- GameMap: malformed text input is rejected. ----

    @Test
    void fromTextThrowsOnUnevenRows() {
        String[] rows = { "......", "....." };
        assertThrows(IllegalArgumentException.class, () -> GameMap.fromText(rows),
                "a short row must not silently produce a jagged grid");
    }

    @Test
    void fromTextThrowsOnUnknownCharacter() {
        String[] rows = { "..X.." };
        assertThrows(IllegalArgumentException.class, () -> GameMap.fromText(rows),
                "only ., #, ~ and B are valid tile characters");
    }

    // ---- GameMap: off-map pixel lookups return null. ----

    @Test
    void getTileAtPixelReturnsNullOutsideMap() {
        GameMap map = GameMap.fromText(Maps.MAP_01);
        assertNull(map.getTileAtPixel(-1, 100), "left of the map");
        assertNull(map.getTileAtPixel(100, -1), "above the map");
        assertNull(map.getTileAtPixel(map.getWidth(), 100), "right of the map");
        assertNull(map.getTileAtPixel(100, map.getHeight()), "below the map");
    }

    // ---- GameMap.collidesWithSolid. ----

    @Test
    void collidesWithSolidIsFalseOnOpenGround() {
        GameMap map = GameMap.fromText(new String[] { "......", "......" });
        // Box centered inside tile (row 1, col 3): fully on ground, no wall near.
        Hitbox box = new Hitbox(3 * map.getTileSize() + map.getTileSize() / 2.0,
                map.getTileSize() + map.getTileSize() / 2.0, 24, 30);
        assertFalse(map.collidesWithSolid(box));
    }

    @Test
    void collidesWithSolidIsTrueWhenBoxEntersWallByOnePixel() {
        GameMap map = GameMap.fromText(new String[] { ".....", "..#..", "....." });
        // The wall at (row 1, col 2) spans x 64..96, y 32..64. A 24x30 box
        // centered at (53, 48) has right=65, top=33, bottom=63: it pokes 1 px
        // into the wall, so the overlap has positive area and must collide.
        Hitbox box = new Hitbox(53, 48, 24, 30);
        assertTrue(map.collidesWithSolid(box),
                "a 1 px penetration of a wall tile counts as a collision");
    }

    @Test
    void collidesWithSolidIsFalseWhenBoxHangsOffTheMapEdge() {
        GameMap map = GameMap.fromText(new String[] { ".....", ".....", "....." });
        // Ground-only map, tile edge 32, width 5*32=160. Off-map cells are not
        // solids, so leaving the grid must not report a wall collision.
        Hitbox halfOut = new Hitbox(map.getWidth() + 5, 48, 24, 30);
        assertFalse(map.collidesWithSolid(halfOut), "half of the box off the right edge");
        Hitbox fullyOut = new Hitbox(map.getWidth() + 40, 48, 24, 30);
        assertFalse(map.collidesWithSolid(fullyOut), "the whole box off the right edge");
    }

    // ---- Pathfinder: routing rules (no Swing, no GamePanel). ----

    // An actor hitbox centered on the middle of one tile.
    private static Hitbox boxAtTileCenter(GameMap map, int row, int col,
                                          double width, double height) {
        return new Hitbox((col + 0.5) * map.getTileSize(),
                (row + 0.5) * map.getTileSize(), width, height);
    }

    // A wall block between start and goal forces the route over or under it;
    // no tile of the returned path may sit inside the wall rectangle.
    @Test
    void pathfinderRoutesAroundAWall() {
        GameMap map = GameMap.fromText(new String[] {
                ".......",
                ".####..",
                ".####..",
                ".####..",
                "......." });
        List<int[]> path = Pathfinder.findPath(map, 2, 0, 2, 6);
        assertFalse(path.isEmpty(), "open ground exists above and below the wall");
        assertArrayEquals(new int[] { 2, 0 }, path.get(0), "route starts at the start tile");
        assertArrayEquals(new int[] { 2, 6 }, path.get(path.size() - 1),
                "route ends at the goal tile");
        for (int i = 1; i < path.size(); i++) {
            int[] a = path.get(i - 1);
            int[] b = path.get(i);
            assertEquals(1, Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1])),
                    "consecutive tiles must be adjacent");
        }
        for (int i = 0; i < path.size(); i++) {
            int[] tile = path.get(i);
            boolean insideWallBlock = tile[0] >= 1 && tile[0] <= 3
                    && tile[1] >= 1 && tile[1] <= 4;
            assertFalse(insideWallBlock, "the route must go around the wall, not through it");
        }
    }

    // Start and goal on the same tile: the path is exactly that one tile.
    @Test
    void sameStartAndGoalYieldsOneTilePath() {
        GameMap map = GameMap.fromText(new String[] { ".....", ".....", "....." });
        List<int[]> path = Pathfinder.findPath(map, 1, 2, 1, 2);
        assertEquals(1, path.size(), "a path to your own tile is just that tile");
        assertArrayEquals(new int[] { 1, 2 }, path.get(0));
    }

    @Test
    void wallGoalYieldsEmptyPath() {
        GameMap map = GameMap.fromText(new String[] { "...", ".#.", "..." });
        assertTrue(Pathfinder.findPath(map, 0, 0, 1, 1).isEmpty(),
                "a goal on a wall tile is not a destination");
    }

    // A goal tile ringed by walls on all eight sides is unreachable.
    @Test
    void enclosedGoalYieldsEmptyPath() {
        GameMap map = GameMap.fromText(new String[] {
                ".....",
                ".###.",
                ".#.#.",
                ".###.",
                "....." });
        assertTrue(Pathfinder.findPath(map, 0, 0, 2, 2).isEmpty(),
                "a goal sealed behind walls cannot be reached");
    }

    // Diagonal moves may not squeeze between two walls meeting at a corner:
    // for every diagonal step, both orthogonal side tiles must be open.
    @Test
    void pathfinderNeverCutsWallCorners() {
        GameMap map = GameMap.fromText(new String[] { "#..", ".#.", "...", "..." });
        List<int[]> path = Pathfinder.findPath(map, 1, 0, 0, 1);
        assertFalse(path.isEmpty(), "a way around the pinched corner must exist");
        for (int i = 1; i < path.size(); i++) {
            int[] a = path.get(i - 1);
            int[] b = path.get(i);
            if (a[0] != b[0] && a[1] != b[1]) {
                assertNotEquals(TileType.WALL, map.getTile(a[0], b[1]),
                        "a diagonal step may not cut a wall corner");
                assertNotEquals(TileType.WALL, map.getTile(b[0], a[1]),
                        "a diagonal step may not cut a wall corner");
            }
        }
    }

    // A 48x48 footprint covers two tile rows; a one-tile-tall gap in a wall
    // barrier leaves no legal 2x2 stand, so the barrier cannot be crossed.
    @Test
    void wideBoxCannotPassOneTileGap() {
        GameMap map = GameMap.fromText(new String[] { "...#...", ".......", "...#..." });
        Hitbox actor = boxAtTileCenter(map, 1, 1, 48, 48);
        List<Point2D.Double> path = Pathfinder.findPath(map, actor, 176.0, 48.0);
        assertTrue(path.isEmpty(),
                "a 48x48 box needs two free rows at the barrier; the gap is one tile tall");
    }

    // The same gap admits a 24x30 (single-tile) footprint.
    @Test
    void smallBoxPassesOneTileGap() {
        GameMap map = GameMap.fromText(new String[] { "...#...", ".......", "...#..." });
        Hitbox actor = boxAtTileCenter(map, 1, 1, 24, 30);
        List<Point2D.Double> path = Pathfinder.findPath(map, actor, 176.0, 48.0);
        assertFalse(path.isEmpty(), "a 24x30 box fits through the single-tile gap");
        assertEquals(actor.getCenterX(), path.get(0).x, 0.001,
                "the first waypoint is the actor's current center");
        assertEquals(actor.getCenterY(), path.get(0).y, 0.001);
        Point2D.Double last = path.get(path.size() - 1);
        assertEquals(176.0, last.x, 0.001, "the route ends exactly on the goal point");
        assertEquals(48.0, last.y, 0.001, "the route ends exactly on the goal point");
    }

    // ---- PathFollower: waypoint following without Swing or GamePanel. ----

    // Minimal PathFollower.Mover for tests: a box that moves straight toward
    // a point at a constant speed and snaps once the remaining distance fits
    // in one step (mirroring Player's moveTowards contract).
    private static final class TestMover implements PathFollower.Mover {
        private double x;
        private double y;
        private final double speed;
        private final Hitbox hitbox;

        TestMover(double x, double y, double speed, double width, double height) {
            this.x = x;
            this.y = y;
            this.speed = speed;
            this.hitbox = new Hitbox(x, y, width, height);
        }

        public double getX() {
            return x;
        }

        public double getY() {
            return y;
        }

        public Hitbox getHitbox() {
            return hitbox;
        }

        public boolean moveTowards(double targetX, double targetY, double dt) {
            double dx = targetX - x;
            double dy = targetY - y;
            double dist = Math.hypot(dx, dy);
            double step = speed * dt;
            if (dist <= Math.max(step, 0.5)) {
                setPosition(targetX, targetY);
                return false;
            }
            setPosition(x + dx / dist * step, y + dy / dist * step);
            return true;
        }

        public void setPosition(double newX, double newY) {
            this.x = newX;
            this.y = newY;
            this.hitbox.setCenter(newX, newY);
        }
    }

    // Given a goal, the follower drives the mover around a wall barrier and
    // clears the goal once the mover arrives.
    @Test
    void followerReachesGoalAroundWall() {
        GameMap map = GameMap.fromText(new String[] {
                ".......",
                "...#...",
                "...#...",
                "...#...",
                "......." });
        TestMover mover = new TestMover(48.0, 80.0, 200.0, 24.0, 30.0);
        PathFollower follower = new PathFollower();
        follower.setGoal(176.0, 80.0);
        for (int i = 0; i < 2000 && follower.hasGoal(); i++) {
            follower.update(map, mover, 0.02);
        }
        assertFalse(follower.hasGoal(), "the route finishes and the goal is cleared");
        assertEquals(176.0, mover.getX(), 1.0, "the mover arrives at the goal x");
        assertEquals(80.0, mover.getY(), 1.0, "the mover arrives at the goal y");
    }

    // With no goal set there is no path to follow: update must leave the
    // mover untouched.
    @Test
    void followerWithoutGoalDoesNotMoveMover() {
        GameMap map = GameMap.fromText(new String[] { ".......", ".......", "......." });
        TestMover mover = new TestMover(48.0, 48.0, 200.0, 24.0, 30.0);
        PathFollower follower = new PathFollower();
        for (int i = 0; i < 100; i++) {
            follower.update(map, mover, 0.02);
        }
        assertFalse(follower.hasGoal(), "no goal was ever set");
        assertEquals(48.0, mover.getX(), 0.0001, "an empty path must not move the mover");
        assertEquals(48.0, mover.getY(), 0.0001, "an empty path must not move the mover");
    }

    // ---- River: a RIVER tile under the player's center halves the speed. ----

    // Builds a PLAYING game whose current level is a 6x6 map of the given rows
    // with no enemies, then places the player's center at (px, py). Game owns
    // the movement rules, so the river factor is exercised through
    // Game.update (headless: no Swing, no GamePanel). LEVELS is a public array,
    // so slot 0 can be swapped without touching game code; every river test
    // installs its own map before starting.
    private static Game startGameOn(String[] rows, double px, double py) {
        GameMap map = GameMap.fromText(rows);
        Game.LEVELS[0] = new Game.Level(map, 0, 0);
        Player player = new Player(0.0, 0.0);
        Game game = new Game(player);
        game.onEnterPressed();      // load level 0 (our map), enters PLAYING
        game.getPlayer().setPosition(px, py);
        return game;
    }

    @Test
    void playerMovesFullDistanceOnGround() {
        Game game = startGameOn(new String[] { "......", "......", "......",
                "......", "......", "......" }, 96.0, 96.0);
        // baseSpeed 250 px/s * dt 0.1 = 25 px on plain ground.
        game.update(0.1, 1, 0);
        assertEquals(96.0 + 25.0, game.getPlayer().getX(), 0.001,
                "ground keeps the full base speed");
    }

    @Test
    void playerMovesHalfDistanceOnRiver() {
        Game game = startGameOn(new String[] { "......", "......", "......",
                "..~...", "......", "......" }, 80.0, 112.0);
        // Center (80, 112) sits in tile (row 3, col 2): x 64..96, y 96..128,
        // which is the '~'. Same dt and direction as the ground test, so the
        // expected distance is half: 250 * 0.1 * 0.5 = 12.5 px.
        game.update(0.1, 1, 0);
        assertEquals(80.0 + 12.5, game.getPlayer().getX(), 0.001,
                "a river tile halves the per-tick move");
    }

    @Test
    void riverMoveIsHalfOfGroundMoveForSameDt() {
        Game onGround = startGameOn(new String[] { "......", "......", "......",
                "......", "......", "......" }, 96.0, 96.0);
        Game onRiver = startGameOn(new String[] { "......", "......", "......",
                "..~...", "......", "......" }, 80.0, 112.0);
        onGround.update(0.1, 1, 0);
        onRiver.update(0.1, 1, 0);
        double groundDist = onGround.getPlayer().getX() - 96.0;
        double riverDist = onRiver.getPlayer().getX() - 80.0;
        assertEquals(groundDist / 2.0, riverDist, 0.001,
                "the river covers half the distance the ground covers in the same dt");
    }

    // ---- Attack: firing rules in Game.tryAttack. ----
    // Expected values come from the decision log: range 600 px, cooldown 1.0 s,
    // no shot while hidden, while moving (WASD), without a clear line of sight,
    // or with no enemy at/near the cursor (48 px).

    // Builds a map of the given size filled with ground, with a wall border.
    private static String[] openRows(int cols, int rows) {
        String[] out = new String[rows];
        for (int r = 0; r < rows; r++) {
            StringBuilder line = new StringBuilder();
            for (int c = 0; c < cols; c++) {
                boolean border = r == 0 || r == rows - 1 || c == 0 || c == cols - 1;
                line.append(border ? '#' : '.');
            }
            out[r] = line.toString();
        }
        return out;
    }

    // Returns a copy of rows with the character at (row, col) replaced.
    private static String[] withTile(String[] rows, int row, int col, char tile) {
        String[] out = new String[rows.length];
        for (int r = 0; r < rows.length; r++) {
            out[r] = rows[r];
        }
        char[] line = out[row].toCharArray();
        line[col] = tile;
        out[row] = new String(line);
        return out;
    }

    // Center of tile (row, col) in pixels.
    private static double tileCenter(int index) {
        return index * 32 + 16;
    }

    // A PLAYING game on the given map with the player at tile (2, 2) and one
    // melee enemy at tile (2, enemyCol), on the same row.
    private static Game attackGame(String[] rows, int enemyCol) {
        Game game = startGameOn(rows, tileCenter(2), tileCenter(2));
        game.addEnemy(new Enemy.Melee(tileCenter(enemyCol), tileCenter(2), 160.0));
        return game;
    }

    @Test
    void attackFiresAtEnemyInRangeWithClearLine() {
        Game game = attackGame(openRows(26, 5), 12);   // 320 px away
        Enemy target = game.getEnemies().get(0);
        assertTrue(game.tryAttack(target.getX(), target.getY()),
                "enemy 320 px away with nothing in between can be shot");
        assertEquals(1, game.getArrows().size(), "one arrow is fired");
    }

    @Test
    void attackAimsAtEnemyNearCursor() {
        Game game = attackGame(openRows(26, 5), 12);
        Enemy target = game.getEnemies().get(0);
        // cursor 40 px from the enemy's center: inside the 48 px pickup radius.
        assertTrue(game.tryAttack(target.getX(), target.getY() + 40.0),
                "an enemy within 48 px of the cursor is picked as the target");
    }

    @Test
    void attackWithNoEnemyNearCursorFails() {
        Game game = attackGame(openRows(26, 5), 12);
        Enemy target = game.getEnemies().get(0);
        assertFalse(game.tryAttack(target.getX() - 200.0, target.getY()),
                "cursor 200 px from every enemy picks no target");
        assertEquals(0, game.getArrows().size(), "no arrow is fired");
    }

    @Test
    void secondShotWithinCooldownFails() {
        Game game = attackGame(openRows(26, 5), 12);
        Enemy target = game.getEnemies().get(0);
        assertTrue(game.tryAttack(target.getX(), target.getY()));
        assertFalse(game.tryAttack(target.getX(), target.getY()),
                "a second shot right away is blocked by the 1 s cooldown");
        assertEquals(1, game.getArrows().size(), "still only one arrow");
    }

    @Test
    void shotAllowedAgainAfterCooldown() {
        Game game = attackGame(openRows(26, 5), 12);
        Enemy target = game.getEnemies().get(0);
        assertTrue(game.tryAttack(target.getX(), target.getY()));
        game.update(1.0, 0, 0);   // 1 s passes, player stands still
        assertTrue(game.tryAttack(target.getX(), target.getY()),
                "after 1 s the cooldown is over");
    }

    @Test
    void attackOutOfRangeFails() {
        Game game = attackGame(openRows(26, 5), 22);   // 640 px away
        Enemy target = game.getEnemies().get(0);
        assertFalse(game.tryAttack(target.getX(), target.getY()),
                "an enemy 640 px away is outside the 600 px range");
    }

    @Test
    void attackJustInsideRangeWorks() {
        Game game = attackGame(openRows(26, 5), 20);   // 576 px away
        Enemy target = game.getEnemies().get(0);
        assertTrue(game.tryAttack(target.getX(), target.getY()),
                "an enemy 576 px away is inside the 600 px range");
    }

    @Test
    void wallBetweenPlayerAndEnemyBlocksShot() {
        String[] rows = openRows(26, 5);
        for (int r = 1; r < 4; r++) {
            rows = withTile(rows, r, 7, '#');   // wall column between them
        }
        Game game = attackGame(rows, 12);
        Enemy target = game.getEnemies().get(0);
        assertFalse(game.tryAttack(target.getX(), target.getY()),
                "a wall on the line to the target blocks the shot");
    }

    @Test
    void cannotAttackWhileHiddenInBush() {
        String[] rows = withTile(openRows(26, 5), 2, 2, 'B');   // bush under player
        Game game = attackGame(rows, 12);
        game.update(0.01, 0, 0);   // hidden is decided during update
        Enemy target = game.getEnemies().get(0);
        assertFalse(game.tryAttack(target.getX(), target.getY()),
                "the player can't attack from inside a bush");
    }

    @Test
    void cannotAttackWhileMovingWithWasd() {
        Game game = attackGame(openRows(26, 5), 12);
        game.update(0.01, 1, 0);   // a move key is held this tick
        Enemy target = game.getEnemies().get(0);
        assertFalse(game.tryAttack(target.getX(), target.getY()),
                "no shot while a WASD key is held");
    }

    @Test
    void canAttackAfterStoppingWasd() {
        Game game = attackGame(openRows(26, 5), 12);
        game.update(0.01, 1, 0);
        game.update(0.01, 0, 0);   // keys released
        Enemy target = game.getEnemies().get(0);
        assertTrue(game.tryAttack(target.getX(), target.getY()),
                "standing still again allows the shot");
    }

    @Test
    void cannotAttackOnTitleScreen() {
        Game game = new Game(new Player(0.0, 0.0));   // still on TITLE
        assertFalse(game.tryAttack(100.0, 100.0), "no attacking before the game starts");
    }

    // ---- Boosts: pickup, slots, expiry and the five effects. ----
    // Expected values come from the decision log: max 3 held, 5 s on the
    // ground, Heal +10 HP capped at 100, Ghost x1.3 speed and Rage x1.2 damage
    // for 5 s (reusing resets the timer), Dash 192 px over 0.2 s stopping at
    // walls, Flash up to 128 px landing only where the hitbox fits.

    // A PLAYING game with the player at (px, py). One enemy is parked inside
    // the top-left border wall so the level never counts as cleared; it can't
    // move from there and is far from the player.
    private static Game boostGame(String[] rows, double px, double py) {
        Game game = startGameOn(rows, px, py);
        game.addEnemy(new Enemy.Melee(16.0, 16.0, 160.0));
        return game;
    }

    // Drops a boost of the given type under the player and runs one tiny tick
    // so the player picks it up.
    private static Boost giveBoost(Game game, Boost.Type type) {
        Player p = game.getPlayer();
        Boost boost = new Boost(type, p.getX(), p.getY(), 5.0);
        game.getBoosts().add(boost);
        game.update(0.001, 0, 0);
        return boost;
    }

    // Runs ticks of 1/60 s for the given number of frames, standing still.
    private static void runFrames(Game game, int frames) {
        for (int i = 0; i < frames; i++) {
            game.update(1.0 / 60.0, 0, 0);
        }
    }

    @Test
    void walkingOntoBoostPutsItInFirstSlot() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        Boost boost = giveBoost(game, Boost.Type.HEAL);
        assertEquals(boost, game.getHeldBoost(0), "the boost goes into slot 1");
        assertFalse(game.getBoosts().contains(boost), "it is removed from the ground");
    }

    @Test
    void fourthBoostStaysOnGroundWhenThreeHeld() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        giveBoost(game, Boost.Type.HEAL);
        giveBoost(game, Boost.Type.GHOST);
        giveBoost(game, Boost.Type.RAGE);
        Boost fourth = giveBoost(game, Boost.Type.DASH);
        assertTrue(game.getBoosts().contains(fourth), "a full hand leaves it on the ground");
        assertEquals(Boost.Type.HEAL, game.getHeldBoost(0).getType());
        assertEquals(Boost.Type.GHOST, game.getHeldBoost(1).getType());
        assertEquals(Boost.Type.RAGE, game.getHeldBoost(2).getType());
    }

    @Test
    void groundBoostExpiresAfterFiveSeconds() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        Boost far = new Boost(Boost.Type.HEAL, tileCenter(20), tileCenter(4), 5.0);
        game.getBoosts().add(far);
        for (int i = 0; i < 49; i++) {
            game.update(0.1, 0, 0);
        }
        assertTrue(game.getBoosts().contains(far), "still there after 4.9 s");
        game.update(0.2, 0, 0);
        assertFalse(game.getBoosts().contains(far), "gone after 5 s");
    }

    @Test
    void usingEmptySlotDoesNothing() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        game.getPlayer().takeDamage(30);
        game.useBoost(0, 0.0, 0.0);
        assertEquals(70, game.getPlayer().getHealth(), "no boost, no effect");
    }

    @Test
    void usedBoostEmptiesItsSlot() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        giveBoost(game, Boost.Type.HEAL);
        game.useBoost(0, 0.0, 0.0);
        assertNull(game.getHeldBoost(0), "slot 1 is empty after use");
    }

    @Test
    void healRestoresTenHealth() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        game.getPlayer().takeDamage(50);
        giveBoost(game, Boost.Type.HEAL);
        game.useBoost(0, 0.0, 0.0);
        assertEquals(60, game.getPlayer().getHealth(), "50 + 10 = 60");
    }

    @Test
    void healNeverGoesAboveMax() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        game.getPlayer().takeDamage(5);
        giveBoost(game, Boost.Type.HEAL);
        game.useBoost(0, 0.0, 0.0);
        assertEquals(100, game.getPlayer().getHealth(), "95 + 10 is capped at 100");
    }

    @Test
    void ghostStartsFiveSecondTimer() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        giveBoost(game, Boost.Type.GHOST);
        game.useBoost(0, 0.0, 0.0);
        assertEquals(5.0, game.getGhostTimeRemaining(), 0.0001);
    }

    @Test
    void ghostMakesPlayerThirtyPercentFaster() {
        Game normal = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        Game ghost = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        giveBoost(ghost, Boost.Type.GHOST);
        ghost.useBoost(0, 0.0, 0.0);
        double normalStart = normal.getPlayer().getX();
        double ghostStart = ghost.getPlayer().getX();
        normal.update(0.1, 1, 0);
        ghost.update(0.1, 1, 0);
        double normalDist = normal.getPlayer().getX() - normalStart;
        double ghostDist = ghost.getPlayer().getX() - ghostStart;
        assertEquals(25.0, normalDist, 0.001, "250 px/s * 0.1 s");
        assertEquals(normalDist * 1.3, ghostDist, 0.001, "Ghost moves 1.3x as far");
    }

    @Test
    void usingGhostAgainResetsTimerInsteadOfStacking() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        giveBoost(game, Boost.Type.GHOST);
        game.useBoost(0, 0.0, 0.0);
        game.update(2.0, 0, 0);
        assertEquals(3.0, game.getGhostTimeRemaining(), 0.01, "5 - 2 = 3 s left");
        giveBoost(game, Boost.Type.GHOST);
        game.useBoost(0, 0.0, 0.0);
        assertEquals(5.0, game.getGhostTimeRemaining(), 0.01, "reset to 5, not 3 + 5");
    }

    @Test
    void rageStartsFiveSecondTimer() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        giveBoost(game, Boost.Type.RAGE);
        game.useBoost(0, 0.0, 0.0);
        assertEquals(5.0, game.getRageTimeRemaining(), 0.0001);
    }

    @Test
    void rageArrowDealsTwentyPercentMoreDamage() {
        Game game = attackGame(openRows(26, 5), 12);
        Enemy target = game.getEnemies().get(0);
        giveBoost(game, Boost.Type.RAGE);
        game.useBoost(0, 0.0, 0.0);
        assertTrue(game.tryAttack(target.getX(), target.getY()));
        assertEquals(12.0, game.getArrows().get(0).getDamage(), 0.0001, "10 * 1.2");
    }

    @Test
    void normalArrowDealsTenDamage() {
        Game game = attackGame(openRows(26, 5), 12);
        Enemy target = game.getEnemies().get(0);
        assertTrue(game.tryAttack(target.getX(), target.getY()));
        assertEquals(10.0, game.getArrows().get(0).getDamage(), 0.0001);
    }

    @Test
    void dashMoves192PixelsOnOpenGround() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        double startX = game.getPlayer().getX();
        giveBoost(game, Boost.Type.DASH);
        game.useBoost(0, startX + 500.0, game.getPlayer().getY());
        runFrames(game, 20);   // 0.33 s, longer than the 0.2 s dash
        assertEquals(startX + 192.0, game.getPlayer().getX(), 0.01, "960 px/s * 0.2 s");
    }

    @Test
    void dashStopsAtWallAndNeverEndsInsideIt() {
        String[] rows = openRows(26, 9);
        for (int r = 1; r < 8; r++) {
            rows = withTile(rows, r, 8, '#');   // wall at x 256..288, ~3 tiles ahead
        }
        Game game = boostGame(rows, tileCenter(4), tileCenter(4));
        double startX = game.getPlayer().getX();
        giveBoost(game, Boost.Type.DASH);
        game.useBoost(0, startX + 500.0, game.getPlayer().getY());
        runFrames(game, 20);
        Player p = game.getPlayer();
        assertTrue(p.getX() < startX + 192.0, "the wall cut the dash short");
        assertTrue(p.getHitbox().right() <= 256.0, "stopped before the wall");
        assertFalse(game.getMap().collidesWithSolid(p.getHitbox()), "never inside the wall");
    }

    @Test
    void dashWithCursorOnPlayerKeepsBoost() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        giveBoost(game, Boost.Type.DASH);
        Player p = game.getPlayer();
        game.useBoost(0, p.getX(), p.getY());
        assertEquals(Boost.Type.DASH, game.getHeldBoost(0).getType(), "nothing to dash toward");
    }

    @Test
    void flashTeleportsToCursorWithinRange() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        double startX = game.getPlayer().getX();
        giveBoost(game, Boost.Type.FLASH);
        game.useBoost(0, startX + 100.0, game.getPlayer().getY());
        assertEquals(startX + 100.0, game.getPlayer().getX(), 0.0001, "cursor is within 128 px");
    }

    @Test
    void flashIsLimitedTo128Pixels() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        double startX = game.getPlayer().getX();
        giveBoost(game, Boost.Type.FLASH);
        game.useBoost(0, startX + 400.0, game.getPlayer().getY());
        assertEquals(startX + 128.0, game.getPlayer().getX(), 0.0001, "max 128 px");
    }

    @Test
    void flashGoesOverAThinWall() {
        String[] rows = openRows(26, 9);
        for (int r = 1; r < 8; r++) {
            rows = withTile(rows, r, 6, '#');   // 1-tile wall at x 192..224
        }
        Game game = boostGame(rows, tileCenter(4), tileCenter(4));   // x = 144
        giveBoost(game, Boost.Type.FLASH);
        game.useBoost(0, 144.0 + 128.0, game.getPlayer().getY());
        Player p = game.getPlayer();
        assertTrue(p.getHitbox().left() >= 224.0, "landed on the far side of the wall");
        assertFalse(game.getMap().collidesWithSolid(p.getHitbox()), "not inside the wall");
    }

    @Test
    void flashIntoThickWallLandsOnValidSpot() {
        String[] rows = openRows(26, 9);
        for (int r = 1; r < 8; r++) {
            for (int c = 6; c < 12; c++) {
                rows = withTile(rows, r, c, '#');   // wall x 192..384, wider than 128 px
            }
        }
        Game game = boostGame(rows, tileCenter(3), tileCenter(4));   // x = 112
        giveBoost(game, Boost.Type.FLASH);
        game.useBoost(0, 112.0 + 128.0, game.getPlayer().getY());   // cursor in the wall
        Player p = game.getPlayer();
        assertFalse(game.getMap().collidesWithSolid(p.getHitbox()), "never inside a wall");
        assertTrue(p.getHitbox().right() <= 192.0, "stays on the near side");
        assertTrue(p.getX() > 112.0, "still moved toward the cursor");
    }

    @Test
    void flashNeverLeavesTheMap() {
        Game game = boostGame(openRows(26, 9), tileCenter(2), tileCenter(4));
        giveBoost(game, Boost.Type.FLASH);
        game.useBoost(0, -200.0, game.getPlayer().getY());
        Hitbox hb = game.getPlayer().getHitbox();
        assertTrue(hb.left() >= 0.0, "inside the map");
        assertFalse(game.getMap().collidesWithSolid(hb), "not inside the border wall");
    }

    @Test
    void flashWithNoValidSpotKeepsBoost() {
        String[] rows = new String[11];
        for (int r = 0; r < 11; r++) {
            rows[r] = "###########";
        }
        rows = withTile(rows, 5, 5, '.');   // a single open tile, walls far past 128 px
        Game game = boostGame(rows, tileCenter(5), tileCenter(5));
        double startX = game.getPlayer().getX();
        giveBoost(game, Boost.Type.FLASH);
        game.useBoost(0, startX + 100.0, game.getPlayer().getY());
        assertEquals(startX, game.getPlayer().getX(), 0.0001, "player didn't move");
        assertEquals(Boost.Type.FLASH, game.getHeldBoost(0).getType(), "boost not used up");
    }

    @Test
    void boostsDoNothingAfterDefeat() {
        Game game = boostGame(openRows(26, 9), tileCenter(4), tileCenter(4));
        giveBoost(game, Boost.Type.HEAL);
        game.getPlayer().takeDamage(100);
        game.update(0.01, 0, 0);   // death -> DEFEAT
        game.useBoost(0, 0.0, 0.0);
        assertEquals(0, game.getPlayer().getHealth(), "no healing outside PLAYING");
    }
}
