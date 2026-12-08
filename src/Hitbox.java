/**
 * Hitbox class
 * An axis-aligned rectangle described by its center (centerX, centerY) and its
 * size (width, height). This is the collision primitive for entities and
 * projectiles: it can report its four edges, test overlap against another
 * Hitbox, and map itself onto the grid of square tiles that a {@link GameMap}
 * uses.
 *
 * All coordinates are in pixels and use the same screen space as Player/Map:
 * x grows to the right, y grows downward. There is intentionally no dependency
 * on Swing/AWT; a Hitbox is pure geometry so it can be unit tested headless.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class Hitbox {
    // Center of the box and its full edge lengths (all in pixels). The center
    // is mutable so the box can follow a moving entity; width/height stay
    // fixed after construction (movement only ever changes the center).
    private double centerX;
    private double centerY;
    private final double width;
    private final double height;

    /**
     * Builds a hitbox centered at (centerX, centerY) with the given width and
     * height. width and height are the full edge lengths, not half-extents.
     *
     * @param centerX the x-coordinate of the box center, in pixels
     * @param centerY the y-coordinate of the box center, in pixels
     * @param width   the full horizontal edge length, in pixels
     * @param height  the full vertical edge length, in pixels
     */
    public Hitbox(double centerX, double centerY, double width, double height) {
        this.centerX = centerX;
        this.centerY = centerY;
        this.width = width;
        this.height = height;
    }

    // Getters for the defining fields.
    /**
     * Returns the x-coordinate of the box center.
     *
     * @return the center x-coordinate, in pixels
     */
    public double getCenterX() {
        return centerX;
    }

    /**
     * Returns the y-coordinate of the box center.
     *
     * @return the center y-coordinate, in pixels
     */
    public double getCenterY() {
        return centerY;
    }

    /**
     * Returns the full horizontal edge length of the box.
     *
     * @return the width, in pixels
     */
    public double getWidth() {
        return width;
    }

    /**
     * Returns the full vertical edge length of the box.
     *
     * @return the height, in pixels
     */
    public double getHeight() {
        return height;
    }

    /**
     * Moves the box to a new center without changing its size. This is the
     * only mutation during movement: an entity keeps its width/height and
     * just relocates, so callers update the center each tick.
     *
     * @param newCenterX the new center x-coordinate, in pixels
     * @param newCenterY the new center y-coordinate, in pixels
     */
    public void setCenter(double newCenterX, double newCenterY) {
        this.centerX = newCenterX;
        this.centerY = newCenterY;
    }

    // --- Edges -------------------------------------------------------------
    // The four sides in pixels, derived from the center and half-extents.

    /**
     * Returns the x-coordinate of the box's left edge.
     *
     * @return the left edge, in pixels
     */
    public double left() {
        return centerX - width / 2.0;
    }

    /**
     * Returns the x-coordinate of the box's right edge.
     *
     * @return the right edge, in pixels
     */
    public double right() {
        return centerX + width / 2.0;
    }

    /**
     * Returns the y-coordinate of the box's top edge.
     *
     * @return the top edge, in pixels
     */
    public double top() {
        return centerY - height / 2.0;
    }

    /**
     * Returns the y-coordinate of the box's bottom edge.
     *
     * @return the bottom edge, in pixels
     */
    public double bottom() {
        return centerY + height / 2.0;
    }

    // --- Overlap -----------------------------------------------------------
    /**
     * True if this box shares a region of positive area with other. Strict
     * inequalities are used on every axis, so boxes that merely touch along an
     * edge (or meet only at a corner) do NOT count as overlapping.
     *
     * @param other the box to test against this one
     * @return true if the two boxes overlap with positive area; false otherwise
     */
    public boolean overlaps(Hitbox other) {
        return this.left() < other.right()
                && this.right() > other.left()
                && this.top() < other.bottom()
                && this.bottom() > other.top();
    }

    // --- Tile coverage -----------------------------------------------------
    /**
     * The inclusive range of columns spanned by this box, given a tile edge
     * length. Columns run left-to-right (increasing x). The first column is the
     * one containing the box's left edge. A right edge that lands exactly on a
     * tile boundary therefore does NOT pull in the next column.
     *
     * @param tileSize the edge length of one square tile, in pixels
     * @return the index of the first tile column the box overlaps
     */
    public int firstCol(int tileSize) {
        return (int) Math.floor(left() / tileSize);
    }

    /**
     * The last column the box still overlaps by a positive width.
     *
     * @param tileSize the edge length of one square tile, in pixels
     * @return the index of the last tile column the box overlaps
     */
    public int lastCol(int tileSize) {
        return (int) Math.ceil(right() / tileSize) - 1;
    }

    // Same idea vertically: rows run top-to-bottom (increasing y).
    /**
     * Returns the index of the first tile row this box overlaps (top edge).
     *
     * @param tileSize the edge length of one square tile, in pixels
     * @return the index of the first tile row the box overlaps
     */
    public int firstRow(int tileSize) {
        return (int) Math.floor(top() / tileSize);
    }

    /**
     * Returns the index of the last tile row this box still overlaps by a
     * positive height.
     *
     * @param tileSize the edge length of one square tile, in pixels
     * @return the index of the last tile row the box overlaps
     */
    public int lastRow(int tileSize) {
        return (int) Math.ceil(bottom() / tileSize) - 1;
    }

    /**
     * Returns the tile columns this box covers, as the inclusive list from
     * firstCol to lastCol (left-to-right).
     *
     * @param tileSize the edge length of one square tile, in pixels
     * @return the inclusive list of covered tile column indices
     */
    public int[] tileCols(int tileSize) {
        return rangeInclusive(firstCol(tileSize), lastCol(tileSize));
    }

    /**
     * Returns the tile rows this box covers, as the inclusive list from
     * firstRow to lastRow (top-to-bottom).
     *
     * @param tileSize the edge length of one square tile, in pixels
     * @return the inclusive list of covered tile row indices
     */
    public int[] tileRows(int tileSize) {
        return rangeInclusive(firstRow(tileSize), lastRow(tileSize));
    }

    // Shared helper: every integer from lo to hi inclusive (empty if lo > hi).
    private static int[] rangeInclusive(int lo, int hi) {
        if (lo > hi) {
            return new int[0];
        }
        int[] out = new int[hi - lo + 1];
        for (int i = 0; i < out.length; i++) {
            out[i] = lo + i;
        }
        return out;
    }
}
