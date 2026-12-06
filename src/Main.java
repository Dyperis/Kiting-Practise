import javax.swing.*;
import java.awt.*;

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
            game.addEnemy(new Enemy.Melee(map.getWidth() * 0.25, map.getHeight() * 0.25, 160.0));
            game.addEnemy(new Enemy.Ranged(map.getWidth() * 0.75, map.getHeight() * 0.75, 120.0));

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
}