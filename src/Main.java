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
            GameMap map = GameMap.fromText(Maps.MAP_02);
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

            // Set up the frame parameters and make visible
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(800, 600);
            frame.setLocationRelativeTo(null);
            frame.add(panel);
            frame.setVisible(true);

            // The panel must have keyboard focus or its KeyListener (WASD)
            // never fires, so the player would be uncontrollable.
            panel.requestFocusInWindow();
        });
    }
}