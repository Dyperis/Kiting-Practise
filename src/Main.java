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

            // Create the player (start location 200, 200) and the game that
            // owns it. The game advances the player; the panel just paints.
            Player player = new Player(200.0, 200.0);
            Game game = new Game(player);

            // Initialize GamePanel to be a dark green, giving it the game so
            // it can run the loop and forward WASD input to the player.
            GamePanel panel = new GamePanel(Color.decode("#2f7a30"), game);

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