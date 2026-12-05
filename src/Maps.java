/**
 * Maps class
 * Holds the game's maps as arrays of text rows. Each row is one String and
 * each character in it is one tile, decoded by GameMap.fromText(...):
 * '.' = GROUND, '#' = WALL, '~' = RIVER, 'B' = BUSH. Every row in a map must
 * be the same length so the grid stays rectangular.
 *
 * @author Purdue CS
 * @version December 5, 2026
 */
public class Maps {

    // The first map: 17 rows x 25 columns (25 x 32 = 800 px wide,
    // 17 x 32 = 544 px tall, leaving ~56 px below for the WASD/MOUSE toggle).
    // The player spawns at the center tile (col 12, row 8), so row 8 is kept
    // clear. Both rivers stop short of the map edges so they can be walked around.
    public static final String[] MAP_01 = {
        "#########################",
        "#.###..........~~....BB.#",
        "#...#..........~~....BB.#",
        "#...#....BB....~~.......#",
        "#........BB....~~...###.#",
        "#BB............~~.....#.#",
        "#BB....##.............#.#",
        "#......#................#",
        "#.......................#",
        "#.........##.....BB.....#",
        "#.~~......#......BB.....#",
        "#.~~....................#",
        "#.~~...BB.......###.....#",
        "#.~~...BB.........#...BB#",
        "#.~~..............#...BB#",
        "#.~~.....###............#",
        "#########################"
    };

        public static final String[] MAP_02 = {
        "#########################",
        "#.###....##....~~....BB.#",
        "#.###....##....~~....BB.#",
        "#.###....BB....~~....BB.#",
        "#........BB.##.~~...###.#",
        "#BB.....~~..##.~~...###.#",
        "#BB....##~.....~~...###.#",
        "#......#.~....~~........#",
        "#.....~.~~....~~........#",
        "#B~~.BB...##..~~.BB....##",
        "#B~~.BB...#B..~~.BB....##",
        "#.~~.......#..~~........#",
        "#.~~...BB..##.~~###.....#",
        "#.~~...BB###.....B#...BB#",
        "#.~~......BB.....B#...BB#",
        "#.~~.....###............#",
        "#########################"
    };
}
