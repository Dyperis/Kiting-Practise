/**
 * GameMap class
 * Holds the world as a 2D grid where every cell is a {@link TileType}. This
 * class is purely the map's data model: the grid shape, the tile stored in
 * each cell, and the pixel size of a tile. Actual rendering of those tiles
 * (turning each TileType into a color/shape) lives in the GamePanel's draw
 * code, which switches on the TileType.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class GameMap {
    // Edge length, in pixels, of a single square tile on screen.
    public static final int TILE_SIZE = 32;

    // The grid: tiles[row][col], each entry is one TileType.
    private final TileType[][] tiles;
    // Cached dimensions so drawing/lookups don't repeatedly walk the array.
    private final int rows;
    private final int cols;

    /**
     * Builds a map from an existing grid of tiles. The grid defines both the
     * shape (rows x cols) and the content (which TileType lives in each cell).
     *
     * @param tiles the 2D grid of tile types, indexed [row][col]
     */
    public GameMap(TileType[][] tiles) {
        this.tiles = tiles;
        this.rows = tiles.length;
        // Guard against a zero-width grid before reading row 0.
        this.cols = rows > 0 ? tiles[0].length : 0;
    }

    /**
     * Creates an empty rows x cols grid filled entirely with {@link TileType#GROUND}.
     * Handy for starting a level from a blank field before stamping features in.
     *
     * @param rows the number of tile rows in the grid
     * @param cols the number of tile columns in the grid
     */
    public GameMap(int rows, int cols) {
        this.tiles = new TileType[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                this.tiles[r][c] = TileType.GROUND;
            }
        }
        this.rows = rows;
        this.cols = cols;
    }

    // Number of tile rows in the grid.
    /**
     * Returns the number of tile rows in the grid.
     *
     * @return the row count
     */
    public int getRows() {
        return rows;
    }

    // Number of tile columns in the grid.
    /**
     * Returns the number of tile columns in the grid.
     *
     * @return the column count
     */
    public int getCols() {
        return cols;
    }

    // Pixel edge length of one tile.
    /**
     * Returns the pixel edge length of one square tile.
     *
     * @return the tile size, in pixels
     */
    public int getTileSize() {
        return TILE_SIZE;
    }

    // Total on-screen width of the map in pixels.
    /**
     * Returns the total on-screen width of the map.
     *
     * @return the map width, in pixels
     */
    public int getWidth() {
        return cols * TILE_SIZE;
    }

    // Total on-screen height of the map in pixels.
    /**
     * Returns the total on-screen height of the map.
     *
     * @return the map height, in pixels
     */
    public int getHeight() {
        return rows * TILE_SIZE;
    }

    // Reads the tile type at a grid position. Callers passing live coordinates
    // should guard with inBounds(...) first.
    /**
     * Reads the tile type at a grid position. Callers passing live coordinates
     * should guard with {@link #inBounds(int, int)} first.
     *
     * @param row the tile row index
     * @param col the tile column index
     * @return the TileType stored in that cell
     */
    public TileType getTile(int row, int col) {
        return tiles[row][col];
    }

    /**
     * Returns the TileType whose square region contains the world-pixel point
     * (px, py). The tile is chosen by integer-division on TILE_SIZE (so the
     * point's own cell is found with Math.floor). Out-of-map points have no
     * tile, so this returns null and callers must null-check (e.g. isHidden
     * treats null as "not a bush").
     *
     * @param px the world-pixel x-coordinate
     * @param py the world-pixel y-coordinate
     * @return the tile at that pixel, or null when the point lies off the map
     */
    public TileType getTileAtPixel(double px, double py) {
        int row = (int) Math.floor(py / TILE_SIZE);
        int col = (int) Math.floor(px / TILE_SIZE);
        if (!inBounds(row, col)) {
            return null;
        }
        return tiles[row][col];
    }

    // Overwrites the tile at a grid position.
    /**
     * Overwrites the tile at a grid position.
     *
     * @param row  the tile row index
     * @param col  the tile column index
     * @param type the TileType to store in that cell
     */
    public void setTile(int row, int col, TileType type) {
        tiles[row][col] = type;
    }

    // True when (row, col) is a valid index into the grid.
    /**
     * True when (row, col) is a valid index into the grid.
     *
     * @param row the tile row index
     * @param col the tile column index
     * @return true when the coordinates fall inside the grid; false otherwise
     */
    public boolean inBounds(int row, int col) {
        return row >= 0 && row < rows && col >= 0 && col < cols;
    }

    /**
     * Returns a Hitbox that exactly covers the square tile at (row, col): a
     * TILE_SIZE x TILE_SIZE box whose center sits at the middle of that cell's
     * pixel region (col * TILE + TILE/2, row * TILE + TILE/2). This lets a
     * caller test an entity's hitbox against a specific tile's footprint.
     *
     * @param row the tile row index
     * @param col the tile column index
     * @return a Hitbox spanning exactly that tile's region
     */
    public Hitbox getTileHitbox(int row, int col) {
        double cx = col * TILE_SIZE + TILE_SIZE / 2.0;
        double cy = row * TILE_SIZE + TILE_SIZE / 2.0;
        return new Hitbox(cx, cy, TILE_SIZE, TILE_SIZE);
    }

    /**
     * True when the given entity box overlaps any solid tile (see
     * TileType.isSolid). Only cells inside the grid are examined, so a box that
     * pokes past the map edge is not reported as colliding here; callers that
     * also want to keep entities on-map clamp their position separately.
     *
     * @param box the entity hitbox to test against the grid's solid tiles
     * @return true when the box overlaps at least one solid tile; false otherwise
     */
    public boolean collidesWithSolid(Hitbox box) {
        int firstC = Math.max(0, box.firstCol(TILE_SIZE));
        int lastC = Math.min(cols - 1, box.lastCol(TILE_SIZE));
        int firstR = Math.max(0, box.firstRow(TILE_SIZE));
        int lastR = Math.min(rows - 1, box.lastRow(TILE_SIZE));
        for (int r = firstR; r <= lastR; r++) {
            for (int c = firstC; c <= lastC; c++) {
                // Skip open terrain quickly; only solid cells need a real test.
                if (!tiles[r][c].isSolid()) {
                    continue;
                }
                if (box.overlaps(getTileHitbox(r, c))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Builds a map from text rows: each String is one row and each character
     * is one tile ('.' = GROUND, '#' = WALL, '~' = RIVER, 'B' = BUSH). Every
     * row must be the same length, otherwise the grid would not be rectangular.
     *
     * @param rows the text rows describing the map, top-to-bottom
     * @return a GameMap built from the decoded tile grid
     * @throws IllegalArgumentException if the rows are not all the same length
     */
    public static GameMap fromText(String[] rows) {
        // A zero-row map is trivially valid; hand back an empty grid.
        if (rows.length == 0) {
            return new GameMap(new TileType[0][0]);
        }
        int cols = rows[0].length();
        TileType[][] grid = new TileType[rows.length][cols];
        for (int r = 0; r < rows.length; r++) {
            if (rows[r].length() != cols) {
                throw new IllegalArgumentException("Row " + r + " has length "
                        + rows[r].length() + ", expected " + cols);
            }
            for (int c = 0; c < cols; c++) {
                grid[r][c] = charToTile(rows[r].charAt(c));
            }
        }
        return new GameMap(grid);
    }

    // Translates one text character into the TileType it represents.
    private static TileType charToTile(char ch) {
        switch (ch) {
            case '.': return TileType.GROUND;
            case '#': return TileType.WALL;
            case '~': return TileType.RIVER;
            case 'B': return TileType.BUSH;
            default:
                throw new IllegalArgumentException(
                        "Unknown tile character: '" + ch + "'");
        }
    }
}
