import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Eight-direction A* pathfinding on the game's tile grid.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class Pathfinder {
    private static final double SQRT2 = Math.sqrt(2);
    private static final int[] dRow = {-1, -1, -1, 0, 0, 1, 1, 1};
    private static final int[] dCol = {-1, 0, 1, -1, 1, -1, 0, 1};

    /**
     * Returns the movement cost of entering a tile of the given type. Ground and
     * bush cost 1, river costs 2, and walls (and any other type) are impassable.
     *
     * @param t the tile type to evaluate
     * @return the traversal cost, or {@link Double#POSITIVE_INFINITY} if impassable
     */
    public static double tileCost(TileType t) {
        switch (t) {
            case GROUND:
            case BUSH: return 1;
            case RIVER: return 2;
            case WALL:
            default: return Double.POSITIVE_INFINITY;
        }
    }

    private static class Node {
        final int row;
        final int col;
        final double g;
        final double f;

        Node(int row, int col, double g, double f) {
            this.row = row;
            this.col = col;
            this.g = g;
            this.f = f;
        }
    }

    /**
     * Original tile-based API. Both endpoints are included as [row, col].
     *
     * @param map      the game map providing tile types and dimensions
     * @param startRow the row index of the starting tile
     * @param startCol the column index of the starting tile
     * @param goalRow  the row index of the goal tile
     * @param goalCol  the column index of the goal tile
     * @return the list of [row, col] tiles from start to goal, or an empty list if no path exists
     */
    public static List<int[]> findPath(GameMap map, int startRow, int startCol,
                                       int goalRow, int goalCol) {
        return findTilePath(map, startRow, startCol, goalRow, goalCol, 1, 1);
    }

    /**
     * Returns world-pixel centers for a moving character, from its current
     * hitbox center to (goalX, goalY). An empty list means the box cannot
     * make the trip. Follow the points in order, starting at index 1.
     *
     * @param map   the game map providing tile types and dimensions
     * @param actor the moving character's hitbox, used for its footprint and starting center
     * @param goalX the world-pixel x-coordinate of the goal
     * @param goalY the world-pixel y-coordinate of the goal
     * @return the ordered list of world-pixel waypoints, or an empty list if no path exists
     */
    public static List<Point2D.Double> findPath(GameMap map, Hitbox actor,
                                                 double goalX, double goalY) {
        List<Point2D.Double> points = new ArrayList<>();
        if (map == null || actor == null || !(actor.getWidth() > 0 && actor.getHeight() > 0)) {
            return points;
        }

        Hitbox goal = new Hitbox(goalX, goalY, actor.getWidth(), actor.getHeight());
        if (!fitsOnMap(map, actor) || !fitsOnMap(map, goal)) {
            return points;
        }

        int tileSize = map.getTileSize();
        int rowsTall = (int) Math.ceil(actor.getHeight() / tileSize);
        int colsWide = (int) Math.ceil(actor.getWidth() / tileSize);
        int startRow = nearestAnchor(actor.getCenterY(), tileSize, rowsTall);
        int startCol = nearestAnchor(actor.getCenterX(), tileSize, colsWide);
        int goalRow = nearestAnchor(goalY, tileSize, rowsTall);
        int goalCol = nearestAnchor(goalX, tileSize, colsWide);
        List<int[]> tiles = findTilePath(map, startRow, startCol, goalRow, goalCol,
                rowsTall, colsWide);
        if (tiles.isEmpty()) {
            return points;
        }

        points.add(new Point2D.Double(actor.getCenterX(), actor.getCenterY()));
        if (tiles.size() > 1 || !clearBetweenBoxes(map, actor, goal)) {
            for (int[] tile : tiles) {
                // Center the actor in its footprint. A two-tile-wide actor can
                // walk down the seam between two columns in a narrow hallway.
                double x = (tile[1] + colsWide / 2.0) * tileSize;
                double y = (tile[0] + rowsTall / 2.0) * tileSize;
                addWaypoint(points, x, y);
            }
        }
        addWaypoint(points, goalX, goalY);
        return points;
    }

    // Nearest top/left tile of the footprint. Its covered tiles are also
    // covered by the actual box, so moving into alignment is collision-free.
    private static int nearestAnchor(double center, int tileSize, int span) {
        return (int) Math.round(center / tileSize - span / 2.0);
    }

    private static void addWaypoint(List<Point2D.Double> points, double x, double y) {
        Point2D.Double last = points.get(points.size() - 1);
        if (last.x != x || last.y != y) {
            points.add(new Point2D.Double(x, y));
        }
    }

    private static boolean fitsOnMap(GameMap map, Hitbox box) {
        return box.left() >= 0 && box.top() >= 0
                && box.right() <= map.getWidth() && box.bottom() <= map.getHeight()
                && clearBetweenBoxes(map, box, box);
    }

    // All tiles in the bounding rectangle must be clear to use the direct
    // segment. Hitbox uses positive-area overlap, so touching a wall is OK.
    private static boolean clearBetweenBoxes(GameMap map, Hitbox a, Hitbox b) {
        int size = map.getTileSize();
        return clearTiles(map,
                Math.min(a.firstRow(size), b.firstRow(size)),
                Math.min(a.firstCol(size), b.firstCol(size)),
                Math.max(a.lastRow(size), b.lastRow(size)),
                Math.max(a.lastCol(size), b.lastCol(size)));
    }

    private static boolean clearTiles(GameMap map, int top, int left, int bottom, int right) {
        if (!map.inBounds(top, left) || !map.inBounds(bottom, right)) {
            return false;
        }
        for (int row = top; row <= bottom; row++) {
            for (int col = left; col <= right; col++) {
                if (map.getTile(row, col) == TileType.WALL) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean canStandAt(GameMap map, int row, int col, int rowsTall, int colsWide) {
        return clearTiles(map, row, col, row + rowsTall - 1, col + colsWide - 1);
    }

    // Each search node is the top-left tile of the actor's aligned footprint.
    private static List<int[]> findTilePath(GameMap map, int startRow, int startCol,
                                             int goalRow, int goalCol, int rowsTall, int colsWide) {
        List<int[]> path = new ArrayList<>();
        if (map == null || !canStandAt(map, startRow, startCol, rowsTall, colsWide)
                || !canStandAt(map, goalRow, goalCol, rowsTall, colsWide)) {
            return path;
        }
        if (startRow == goalRow && startCol == goalCol) {
            path.add(new int[]{startRow, startCol});
            return path;
        }

        int rows = map.getRows();
        int cols = map.getCols();
        double[][] gCost = new double[rows][cols];
        for (double[] row : gCost) {
            Arrays.fill(row, Double.POSITIVE_INFINITY);
        }
        boolean[][] closed = new boolean[rows][cols];
        int[][] cameFrom = new int[rows * cols][2];
        cameFrom[startRow * cols + startCol][0] = -1;
        cameFrom[startRow * cols + startCol][1] = -1;

        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
        gCost[startRow][startCol] = 0;
        open.add(new Node(startRow, startCol, 0, heuristic(startRow, startCol, goalRow, goalCol)));

        while (!open.isEmpty()) {
            Node cur = open.poll();
            if (closed[cur.row][cur.col]) {
                continue;
            }
            closed[cur.row][cur.col] = true;
            if (cur.row == goalRow && cur.col == goalCol) {
                break;
            }

            for (int d = 0; d < dRow.length; d++) {
                int nr = cur.row + dRow[d];
                int nc = cur.col + dCol[d];
                if (!canStandAt(map, nr, nc, rowsTall, colsWide) || closed[nr][nc]) {
                    continue;
                }
                boolean diagonal = dRow[d] != 0 && dCol[d] != 0;
                if (diagonal && (!canStandAt(map, cur.row, nc, rowsTall, colsWide)
                        || !canStandAt(map, nr, cur.col, rowsTall, colsWide))) {
                    continue;
                }
                // Terrain speed is determined by the tile under the center.
                TileType terrain = map.getTile(nr + rowsTall / 2, nc + colsWide / 2);
                double step = diagonal ? SQRT2 : 1;
                double newG = cur.g + step * tileCost(terrain);
                if (newG < gCost[nr][nc]) {
                    gCost[nr][nc] = newG;
                    cameFrom[nr * cols + nc][0] = cur.row;
                    cameFrom[nr * cols + nc][1] = cur.col;
                    open.add(new Node(nr, nc, newG, newG + heuristic(nr, nc, goalRow, goalCol)));
                }
            }
        }

        if (Double.isInfinite(gCost[goalRow][goalCol])) {
            return path;
        }
        int row = goalRow;
        int col = goalCol;
        while (row != -1) {
            path.add(new int[]{row, col});
            int[] parent = cameFrom[row * cols + col];
            row = parent[0];
            col = parent[1];
        }
        Collections.reverse(path);
        return path;
    }

    private static double heuristic(int row, int col, int goalRow, int goalCol) {
        double dx = Math.abs(row - goalRow);
        double dy = Math.abs(col - goalCol);
        return dx + dy + (SQRT2 - 2) * Math.min(dx, dy);
    }
}
