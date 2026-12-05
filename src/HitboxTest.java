import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HitboxTest
 */
public class HitboxTest {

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

    @Test
    void hitboxWithWidth0() {
        Hitbox a = new Hitbox(0, 0, 0, 10);

    }
}
