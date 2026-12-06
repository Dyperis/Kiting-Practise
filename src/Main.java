import javax.swing.*;
import java.awt.*;
import java.util.Random;

/**
 * Main class
 * Creates the SwingUtilities invoke later
 * Initializes the GamePanel object and adds sprites
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

public class Main {

    // Main method for the program
    public static void main(String[] args) {
        // Run the GUI
        createGUI();
    }

    /*
     * Declares the invokeLater()
     * Sets up the JFrame and GamePanel
     * Adds sprites to the GamePanel
     */
    private static void createGUI() {
        SwingUtilities.invokeLater(() -> {
            // Initialize JFrame
            JFrame frame = new JFrame("Kiting Trainer");

            // Build the world from the first text map, then create the player
            // spawning at the center of that map (in pixels). The game
            // advances the player; the panel just paints.
            GameMap map = GameMap.fromText(Maps.MAP_03);
            Player player = new Player(map.getWidth() / 2.0, map.getHeight() / 2.0);
            // Game is given the map so it owns wall-collision: it stops the
            // player from moving into solid tiles.
            Game game = new Game(player, map);

            // Initialize GamePanel to be a dark green, giving it the game so
            // it can run the loop and forward WASD input to the player.
            GamePanel panel = new GamePanel(Color.decode("#2f7a30"), game);
            // Hand the panel the tile grid so it paints the terrain behind
            // the sprites.
            panel.setGameMap(map);

            // Add 1 PixelSprite to the GamePanel and mark it as the player's
            // visual, so its on-screen position tracks Player x/y.
            // Courtesy of Veronica Choulga
            PixelSprite playerSprite = new PixelSprite("assets/MainCharacter.png", 200, 200);
            panel.addSprite(playerSprite);
            panel.setPlayerSprite(playerSprite);

            // Spawn a couple of enemies so the A* chase is observable. They are
            // registered with Game (the list owner) and drawn by the panel; each
            // finds its own path to the player using the shared PathFollower.
            // Each enemy starts on a random ground tile where its whole hitbox
            // fits, at least 8 tiles away from the player.
            Random rng = new Random();
            double minDist = 8 * map.getTileSize();
            Enemy melee = new Enemy.Melee(0, 0, 160.0);
            placeRandomly(melee, map, rng, player.getX(), player.getY(), minDist);
            game.addEnemy(melee);
            Enemy ranged = new Enemy.Ranged(0, 0, 120.0);
            placeRandomly(ranged, map, rng, player.getX(), player.getY(), minDist);
            game.addEnemy(ranged);

            // A normal decorated macOS window (green traffic-light button intact)
            // that opens maximized so the map fills the screen. setLocation-
            // RelToOrigin is omitted because it fights the maximize. A small
            // minimum size keeps the scale-to-fit view usable when un-maximized
            // (the F key toggles maximized/normal; Esc quits).
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setMinimumSize(new Dimension(640, 400));
            frame.add(panel);
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
            frame.setVisible(true);

            // The panel must have keyboard focus or its KeyListener (WASD)
            // never fires, so the player would be uncontrollable.
            panel.requestFocusInWindow();
        });
    }

    /*
     * Moves the enemy to the center of a random GROUND tile where its whole
     * hitbox is clear of walls and that is at least minDist pixels from
     * (avoidX, avoidY). Border rows and columns are skipped. Gives up after
     * 1000 tries and leaves the enemy where it is.
     */
    private static void placeRandomly(Enemy enemy, GameMap map, Random rng,
                                      double avoidX, double avoidY, double minDist) {
        int tile = map.getTileSize();
        double startX = enemy.getX();
        double startY = enemy.getY();
        for (int attempt = 0; attempt < 1000; attempt++) {
            int row = 1 + rng.nextInt(map.getRows() - 2);
            int col = 1 + rng.nextInt(map.getCols() - 2);
            if (map.getTile(row, col) != TileType.GROUND) {
                continue;
            }
            double cx = col * tile + tile / 2.0;
            double cy = row * tile + tile / 2.0;
            double dx = cx - avoidX;
            double dy = cy - avoidY;
            if (Math.sqrt(dx * dx + dy * dy) < minDist) {
                continue;
            }
            enemy.setPosition(cx, cy);
            if (!map.collidesWithSolid(enemy.getHitbox())) {
                return;
            }
        }
        enemy.setPosition(startX, startY);
    }
}
