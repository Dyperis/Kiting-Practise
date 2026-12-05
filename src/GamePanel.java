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
 * input to the Game, offers a WASD/MOUSE control-mode toggle at the bottom,
 * and starts a continuous animation/game timer.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class GamePanel extends JPanel {
    // Fixed timestep (ms) between game ticks. The game advances by this
    // constant each timer fire, so it does not depend on the system clock.
    private static final int TICK_MS = 16;
    private static final double DT = TICK_MS / 1000.0;

    // A list that contains the sprites to be animated
    private final ArrayList<Sprite> sprites;
    // The simulation that owns the player and advances the world
    private final Game game;
    // The sprite that represents the player, kept in sync with Player x/y
    private PixelSprite playerSprite;
    // The tile grid painted as the world background (may be null until set)
    private GameMap gameMap;

    // Tracks which movement keys are currently held down (WASD)
    private boolean up;
    private boolean down;
    private boolean left;
    private boolean right;

    // Bottom control-mode toggle (WASD vs MOUSE)
    private JButton wasdButton;
    private JButton mouseButton;

    public GamePanel(Color color, Game game) {
        this.game = game;
        sprites = new ArrayList<>();
        setFocusable(true);
        setBackground(color);
        // BorderLayout so the play area fills the panel and the control-mode
        // toggle sits pinned along the bottom edge.
        setLayout(new BorderLayout());

        // Clicking the panel grabs keyboard focus so WASD keeps working even
        // if focus is lost (e.g. after alt-tabbing back to the window). In
        // MOUSE mode the same click also becomes a move target.
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                if (game.getMode() == Game.ControlMode.MOUSE) {
                    // World coordinates equal panel pixel coordinates, so the
                    // click point is directly the destination to head toward.
                    game.setMouseTarget(e.getX(), e.getY());
                }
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

        // Build the bottom control-mode toggle bar.
        add(buildModeSelector(), BorderLayout.SOUTH);

        // Start in WASD and reflect that in the buttons.
        updateModeButtons();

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

    /*
     * A row of two buttons that asks the player which control scheme they
     * want: WASD (keyboard) or MOUSE (click-to-move). Selecting one updates
     * the Game's mode and the visual feedback, then returns keyboard focus
     * to the panel so WASD keeps working after a mouse click.
     */
    private JPanel buildModeSelector() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 6));
        bar.setBackground(new Color(20, 20, 20));
        bar.add(new JLabel("Controls:"));

        wasdButton = new JButton("WASD");
        wasdButton.setFocusPainted(false);
        wasdButton.addActionListener(e -> {
            game.setMode(Game.ControlMode.WASD);
            updateModeButtons();
            requestFocusInWindow();
        });

        mouseButton = new JButton("MOUSE");
        mouseButton.setFocusPainted(false);
        mouseButton.addActionListener(e -> {
            game.setMode(Game.ControlMode.MOUSE);
            updateModeButtons();
            requestFocusInWindow();
        });

        bar.add(wasdButton);
        bar.add(mouseButton);
        return bar;
    }

    // Marks the active mode button with a bold font (the other stays plain).
    // Both buttons are always enabled so either scheme can be switched to at
    // any time; disabling the inactive one previously made it unclickable,
    // which is exactly what we want to avoid.
    private void updateModeButtons() {
        boolean wasd = game.getMode() == Game.ControlMode.WASD;
        markActive(wasdButton, wasd);
        markActive(mouseButton, !wasd);
    }

    // Renders the button bold when it is the selected mode, plain otherwise.
    private void markActive(JButton button, boolean active) {
        Font base = button.getFont();
        button.setFont(active ? base.deriveFont(Font.BOLD)
                : base.deriveFont(Font.PLAIN));
    }

    // Registers a sprite that stands in for the player (its location is
    // driven entirely by the Player's coordinates).
    public void setPlayerSprite(PixelSprite s) {
        this.playerSprite = s;
    }

    // Registers the tile grid to paint as the world background.
    public void setGameMap(GameMap map) {
        this.gameMap = map;
    }

    /*
     * Paints the GameMap grid behind everything else. Loops every cell and,
     * using a switch on the cell's TileType, fills its square with the color
     * that represents that terrain. Tiles are axis-aligned squares of size
     * GameMap.getTileSize() starting at the panel's top-left. If no map has
     * been set, this does nothing so the panel still works stand-alone.
     */
    private void drawMap(Graphics2D g2) {
        if (gameMap == null) {
            return;
        }
        Color original = g2.getColor();
        int tileSize = gameMap.getTileSize();
        for (int r = 0; r < gameMap.getRows(); r++) {
            for (int c = 0; c < gameMap.getCols(); c++) {
                // Pixel corner of this tile on screen.
                int x = c * tileSize;
                int y = r * tileSize;

                // Pick the visual for this tile by switching on its type.
                switch (gameMap.getTile(r, c)) {
                    case RIVER:
                        g2.setColor(new Color(52, 120, 190)); // water blue
                        break;
                    case WALL:
                        g2.setColor(new Color(70, 70, 78));   // stone gray
                        break;
                    case BUSH:
                        g2.setColor(new Color(28, 92, 40));   // dense green
                        break;
                    case GROUND:
                    default:
                        g2.setColor(new Color(60, 140, 70));  // open grass
                        break;
                }
                g2.fillRect(x, y, tileSize, tileSize);
            }
        }
        // Restore the caller's color so painting sprites is unaffected.
        g2.setColor(original);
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
        Graphics2D g2 = (Graphics2D) g;
        // Paint the tile grid first so sprites render on top of the terrain.
        drawMap(g2);
        // Loop through sprites and call draw on each
        for (Sprite s : sprites) {
            s.draw(g2, s.getX(), s.getY(), getWidth(), getHeight());
        }
        // In MOUSE mode, draw a straight guide from the player to the clicked
        // target so the player sees where they are heading (no path finding).
        if (game.getMode() == Game.ControlMode.MOUSE && game.isHasTarget()) {
            drawMouseGuide(g2);
        }
        // Debug: outline the player's collision box on top of everything.
        drawDebugHitbox(g2);
    }

    /*
     * Paints a debug outline of the player's hitbox so its exact extent is
     * visible on screen. Reads the box directly from the Player (which keeps
     * it centered on x/y each tick), so the rectangle always matches where
     * collision would actually register. Does nothing if there is no player
     * or no hitbox yet.
     */
    private void drawDebugHitbox(Graphics2D g2) {
        Player p = game.getPlayer();
        if (p == null || p.getHitbox() == null) {
            return;
        }
        Hitbox hb = p.getHitbox();
        int x = (int) Math.round(hb.left());
        int y = (int) Math.round(hb.top());
        int w = (int) Math.round(hb.getWidth());
        int h = (int) Math.round(hb.getHeight());

        Color original = g2.getColor();
        g2.setColor(new Color(255, 0, 0, 220));
        g2.drawRect(x, y, w, h);
        // Crosshair at the center to make the anchor point obvious.
        int cx = (int) Math.round(hb.getCenterX());
        int cy = (int) Math.round(hb.getCenterY());
        g2.drawLine(cx - 4, cy, cx + 4, cy);
        g2.drawLine(cx, cy - 4, cx, cy + 4);
        g2.setColor(original);
    }

    // Draws a line from the player's center to the move target plus a marker
    // dot at the target. Purely a visual aid; it carries no game state.
    private void drawMouseGuide(Graphics2D g2) {
        Player p = game.getPlayer();
        int px = (int) Math.round(p.getX());
        int py = (int) Math.round(p.getY());
        int tx = (int) Math.round(game.getTargetX());
        int ty = (int) Math.round(game.getTargetY());

        Object AA = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new Color(255, 255, 255, 200));
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND, 1f, new float[] { 6f, 6f }, 0f));
        g2.drawLine(px, py, tx, ty);

        // Target marker: a small filled circle centered on the click point.
        int r = 5;
        g2.setColor(new Color(255, 80, 80, 220));
        g2.fillOval(tx - r, ty - r, 2 * r, 2 * r);
        g2.setColor(Color.WHITE);
        g2.drawOval(tx - r, ty - r, 2 * r, 2 * r);

        // Restore prior rendering state so other drawing is unaffected.
        g2.setStroke(new BasicStroke());
        if (AA != null) {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, AA);
        }
    }

}
