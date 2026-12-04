import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;

/**
 * GamePanel class
 * A class that extends JPanel
 * Constructor sets background color, initializes the sprite array, wires WASD
 * input to the Game, and starts a continuous animation/game timer.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class GamePanel extends JPanel {
    // Fixed timestep (ms) between game ticks. The game advances by this
    // constant each timer fire, so it does not depend on the system clock.
    private static final int TICK_MS = 64;
    private static final double DT = TICK_MS / 1000.0;

    // A list that contains the sprites to be animated
    private final ArrayList<Sprite> sprites;
    // The simulation that owns the player and advances the world
    private final Game game;
    // The sprite that represents the player, kept in sync with Player x/y
    private PixelSprite playerSprite;

    // Tracks which movement keys are currently held down (WASD)
    private boolean up;
    private boolean down;
    private boolean left;
    private boolean right;

    public GamePanel(Color color, Game game) {
        this.game = game;
        sprites = new ArrayList<>();
        setFocusable(true);
        setBackground(color);

        // Clicking the panel grabs keyboard focus so WASD keeps working even
        // if focus is lost (e.g. after alt-tabbing back to the window).
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
            }
        });

        // Listen for WASD input so the player can be controlled
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKey(e.getKeyCode(), true);
            }

            @Override
            public void keyReleased(KeyEvent e) {
                handleKey(e.getKeyCode(), false);
            }
        });

        // Continuous game loop: advance one tick then repaint, on a fixed
        // interval. Runs whether or not a key is pressed so the game never
        // pauses when the player is idle.
        new Timer(TICK_MS, e -> {
            game.update(DT, xChange(), yChange());
            // Keep the player's on-screen position synced with its game state
            if (playerSprite != null) {
                Player p = game.getPlayer();
                playerSprite.setPosition(p.getX(), p.getY());
            }
            repaint();
        }).start();
    }

    // Registers a sprite that stands in for the player (its location is
    // driven entirely by the Player's coordinates).
    public void setPlayerSprite(PixelSprite s) {
        this.playerSprite = s;
    }

    // Translate the held-key flags into a -1/0/1 x delta.
    // Negative moves left (backward), positive moves right.
    private int xChange() {
        int dx = 0;
        if (left) {
            dx -= 1;
        }
        if (right) {
            dx += 1;
        }
        return dx;
    }

    // Translate the held-key flags into a -1/0/1 y delta.
    // Negative moves up, positive moves down.
    private int yChange() {
        int dy = 0;
        if (up) {
            dy -= 1;
        }
        if (down) {
            dy += 1;
        }
        return dy;
    }

    // Updates the held-key flags for WASD movement.
    private void handleKey(int code, boolean pressed) {
        switch (code) {
            case KeyEvent.VK_W: up = pressed; break;
            case KeyEvent.VK_S: down = pressed; break;
            case KeyEvent.VK_A: left = pressed; break;
            case KeyEvent.VK_D: right = pressed; break;
            default: break;
        }
    }

    // Method to add sprites to the game panel
    public void addSprite(Sprite s) {
        this.sprites.add(s);
    }

    // Method that loops through all sprites and draws them every time repaint is called by the timer
    protected void paintComponent(Graphics g) {
        // This super call is required!
        super.paintComponent(g);
        // Loop through sprites and call draw on each
        for (Sprite s : sprites) {
            s.draw((Graphics2D) g, s.getX(), s.getY(), getWidth(), getHeight());
        }
    }

}
