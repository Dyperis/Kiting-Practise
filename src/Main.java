import javax.swing.*;
import java.awt.*;

/**
 * Main class
 * Creates the SwingUtilities invoke later
 * Initializes the GamePanel object and adds sprites
 *
 * @author Dang Phan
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

            // Game now owns the whole level progression: maps, the player's
            // spawn (map center) and full HP, and the enemy roster. The player
            // is constructed at the origin only because Game.loadLevel moves it
            // to the level center immediately, so these coordinates are unused.
            Player player = new Player(0.0, 0.0);
            // The game opens on the TITLE home screen and waits for Enter before
            // building level 1 and advancing the world.
            Game game = new Game(player);

            // Initialize GamePanel to be a dark green, giving it the game so
            // it can run the loop and forward WASD input to the player. The
            // panel mirrors Game.getMap() each paint (rebaking the terrain
            // raster whenever the level changes), so no map is handed to it
            // here.
            GamePanel panel = new GamePanel(Color.decode("#2f7a30"), game);

            // Add 1 PixelSprite to the GamePanel and mark it as the player's
            // visual, so its on-screen position tracks Player x/y.
            // Courtesy of Veronica Choulga
            PixelSprite playerSprite = new PixelSprite("assets/MainCharacter.png", 200, 200);
            panel.addSprite(playerSprite);
            panel.setPlayerSprite(playerSprite);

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

            // The panel must have keyboard focus or its KeyListener (WASD /
            // Enter / R) never fires, so the player would be uncontrollable.
            panel.requestFocusInWindow();
        });
    }
}
