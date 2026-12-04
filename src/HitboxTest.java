import java.util.Arrays;

/**
 * HitboxTest
 * Headless test harness for {@link Hitbox}. The project has no build tool or
 * JUnit on its classpath, so this is a plain main() that runs a set of named
 * assertions and exits with status 0 only if every one passes (non-zero
 * otherwise, printing each failure). Covers the four derived edges, the
 * overlaps(...) rule (touching edges/corners must NOT overlap), and the
 * tile-row/col coverage helpers (an edge landing exactly on a tile boundary
 * must NOT include the neighboring tile).
 *
 * Run from the src/ directory:
 *   javac Hitbox.java HitboxTest.java && java HitboxTest
 *
 * @author Purdue CS
 * @version December 4, 2026
 */
public class HitboxTest {
    private static int failures = 0;

    public static void main(String[] args) {
        testEdges();
        testOverlaps();
        testTouchingIsNotOverlap();
        testTileCols();
        testTileRows();
        testSingleTileInside();

        if (failures == 0) {
            System.out.println("ALL TESTS PASSED");
        } else {
            System.out.println(failures + " TEST(S) FAILED");
            System.exit(1);
        }
    }

    // Edges are derived from center +/- half-extents.
    private static void testEdges() {
        Hitbox b = new Hitbox(10, 20, 30, 40);
        assertTrue("edges.left", b.left() == -5);
        assertTrue("edges.right", b.right() == 25);
        assertTrue("edges.top", b.top() == 0);
        assertTrue("edges.bottom", b.bottom() == 40);
    }

    // Genuine intersection of positive area.
    private static void testOverlaps() {
        Hitbox a = new Hitbox(0, 0, 10, 10);
        // Centers 8 apart with half-widths 5+5=10 => 2px of overlap.
        Hitbox b = new Hitbox(8, 0, 10, 10);
        assertTrue("overlaps.positiveArea", a.overlaps(b));
        assertTrue("overlaps.symmetric", b.overlaps(a));
        assertTrue("overlaps.self", a.overlaps(a));

        // Containment: small box fully inside big box still overlaps.
        Hitbox big = new Hitbox(0, 0, 20, 20);
        Hitbox small = new Hitbox(1, 1, 2, 2);
        assertTrue("overlaps.containment", big.overlaps(small));
        assertTrue("overlaps.containment.reverse", small.overlaps(big));

        // Clearly disjoint.
        Hitbox far = new Hitbox(50, 0, 10, 10);
        assertTrue("overlaps.disjoint.false", !a.overlaps(far));
    }

    // Touching along an edge or only at a corner must NOT count as overlapping.
    private static void testTouchingIsNotOverlap() {
        Hitbox a = new Hitbox(0, 0, 10, 10); // right=5, bottom=5

        // Sharing a vertical edge (a.right == b.left).
        Hitbox right = new Hitbox(10, 0, 10, 10); // left=5
        assertTrue("touch.vertical.false", !a.overlaps(right));

        // Sharing a horizontal edge (a.bottom == c.top).
        Hitbox below = new Hitbox(0, 10, 10, 10); // top=5
        assertTrue("touch.horizontal.false", !a.overlaps(below));

        // Meeting only at a corner (a.right==d.left and a.bottom==d.top).
        Hitbox corner = new Hitbox(10, 10, 10, 10); // left=5, top=5
        assertTrue("touch.corner.false", !a.overlaps(corner));
    }

    // tileCols: exact-boundary right edge must not pull in the next column.
    private static void testTileCols() {
        // left=64, right=96 with tileSize=32 => exactly column 2 only.
        Hitbox b = new Hitbox(80, 0, 32, 10); // centerX=80 width=32 => 64..96
        int[] cols = b.tileCols(32);
        assertArrEq("tileCols.exactBoundary", cols, new int[] { 2 });

        // left=80, right=112 straddles columns 2 and 3.
        Hitbox s = new Hitbox(96, 0, 32, 10); // centerX=96 width=32 => 80..112
        assertArrEq("tileCols.straddle", s.tileCols(32), new int[] { 2, 3 });

        // firstCol/lastCol agree with the array bounds.
        assertTrue("tileCols.firstCol", b.firstCol(32) == 2);
        assertTrue("tileCols.lastCol", b.lastCol(32) == 2);
    }

    // tileRows: same boundary rule on the vertical axis.
    private static void testTileRows() {
        // top=64, bottom=128 with tileSize=32 => rows 2 and 3; boundary 128
        // must NOT extend into row 4.
        Hitbox b = new Hitbox(0, 96, 10, 64); // centerY=96 height=64 => 64..128
        assertArrEq("tileRows.twoRows", b.tileRows(32), new int[] { 2, 3 });

        // top=64, bottom=96 => exactly row 2.
        Hitbox one = new Hitbox(0, 80, 10, 32); // centerY=80 height=32 => 64..96
        assertArrEq("tileRows.exactBoundary", one.tileRows(32), new int[] { 2 });
    }

    // A box sitting strictly inside a single tile covers exactly that tile.
    private static void testSingleTileInside() {
        // Entire box within col 3 / row 3 (x 96..128, y 96..128).
        Hitbox b = new Hitbox(104, 104, 8, 8);
        assertArrEq("singleTile.cols", b.tileCols(32), new int[] { 3 });
        assertArrEq("singleTile.rows", b.tileRows(32), new int[] { 3 });
    }

    // --- assertion helpers -------------------------------------------------
    private static void assertTrue(String name, boolean cond) {
        if (cond) {
            System.out.println("PASS " + name);
        } else {
            failures++;
            System.out.println("FAIL " + name);
        }
    }

    private static void assertArrEq(String name, int[] actual, int[] expected) {
        if (Arrays.equals(actual, expected)) {
            System.out.println("PASS " + name);
        } else {
            failures++;
            System.out.println("FAIL " + name
                    + " expected=" + Arrays.toString(expected)
                    + " actual=" + Arrays.toString(actual));
        }
    }
}
