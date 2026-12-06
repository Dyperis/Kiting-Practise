import javax.swing.*;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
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
    // Rasterized map (mapWidth x mapHeight), drawn once at scale 1 and blitted
    // each frame. Drawing the tiles into a single seamless image removes the
    // hairline gaps that appear when many fractional-scaled fillRects abut.
    private BufferedImage mapImage;

    // Tracks which movement keys are currently held down (WASD)
    private boolean up;
    private boolean down;
    private boolean left;
    private boolean right;

    // Bottom control-mode toggle (WASD vs MOUSE)
    private JButton wasdButton;
    private JButton mouseButton;
    // The SOUTH bar itself, kept so the view can subtract its height and
    // avoid hiding the map behind it.
    private JComponent bottomBar;

    // Scale-to-fit transform recomputed every paint: the whole map is shrunk/
    // enlarged to fit the view (panel minus the bottom bar) and centered in it.
    // Game logic always stays in map pixels (32 px tiles); only the drawing is
    // scaled. offsetX/offsetY are the top-left of the scaled map within the
    // view; scale is the uniform factor applied to both axes.
    private double scale = 1.0;
    private double offsetX;
    private double offsetY;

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
                    // The drawing is scaled and centered via scale/offset, so
                    // undo that transform to turn the screen click back into a
                    // world (map-pixel) coordinate to head toward.
                    game.setMouseTarget((e.getX() - offsetX) / scale,
                            (e.getY() - offsetY) / scale);
                }
            }
        });

        // Listen for WASD input (and Esc-to-quit) so the player can be controlled
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    System.exit(0);
                }
                if (e.getKeyCode() == KeyEvent.VK_F) {
                    toggleMaximized();
                }
                handleKey(e.getKeyCode(), true);
            }

            @Override
            public void keyReleased(KeyEvent e) {
                handleKey(e.getKeyCode(), false);
            }
        });

        // Build the bottom control-mode toggle bar.
        bottomBar = buildModeSelector();
        add(bottomBar, BorderLayout.SOUTH);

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

    // Registers the tile grid to paint as the world background and bakes it
    // into mapImage. The image only changes with the map, so it is rebuilt
    // here (not every frame).
    public void setGameMap(GameMap map) {
        this.gameMap = map;
        rebuildMapImage();
    }

    /*
     * F key handler: toggles the containing window between maximized and
     * normal size. The scale-to-fit view recomputes on the next paint, so it
     * adapts to either size automatically. Does nothing if the panel is not
     * inside a Window (e.g. in a headless test).
     */
    private void toggleMaximized() {
        Window w = SwingUtilities.getWindowAncestor(this);
        if (!(w instanceof JFrame)) {
            return;
        }
        JFrame frame = (JFrame) w;
        boolean maximized = (frame.getExtendedState()
                & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH;
        frame.setExtendedState(maximized ? Frame.NORMAL : Frame.MAXIMIZED_BOTH);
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
                        // Walls that form the map border (first/last row or
                        // column) read as black; interior walls stay stone gray.
                        if (r == 0 || r == gameMap.getRows() - 1
                                || c == 0 || c == gameMap.getCols() - 1) {
                            g2.setColor(Color.BLACK);
                        } else {
                            g2.setColor(new Color(70, 70, 78)); // stone gray
                        }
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

    /*
     * Bakes the current gameMap into mapImage by running the existing drawMap
     * code into a fresh BufferedImage at scale 1 (one pixel per map pixel).
     * TYPE_INT_RGB so the background is opaque. Called only from setGameMap.
     */
    private void rebuildMapImage() {
        if (gameMap == null) {
            mapImage = null;
            return;
        }
        mapImage = new BufferedImage(gameMap.getWidth(), gameMap.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D mg = mapImage.createGraphics();
        drawMap(mg);
        mg.dispose();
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

    /*
     * Recomputes the scale-to-fit transform for the whole map. The view is the
     * panel minus the bottom control bar (so the map is never hidden behind it).
     * scale picks the smaller of the horizontal/vertical fit factors so the
     * entire map stays visible; offsetX/offsetY then center the scaled map in
     * the remaining space. Game logic is untouched (still 32 px tiles); only
     * the drawing is transformed.
     */
    private void updateView(int viewW, int viewH) {
        double mapWidth = gameMap != null ? gameMap.getWidth() : 0;
        double mapHeight = gameMap != null ? gameMap.getHeight() : 0;
        if (mapWidth <= 0 || mapHeight <= 0 || viewW <= 0 || viewH <= 0) {
            scale = 1.0;
            offsetX = 0;
            offsetY = 0;
            return;
        }
        scale = Math.min(viewW / mapWidth, viewH / mapHeight);
        offsetX = (viewW - mapWidth * scale) / 2.0;
        offsetY = (viewH - mapHeight * scale) / 2.0;
    }

    // Method that loops through all sprites and draws them every time repaint is called by the timer
    protected void paintComponent(Graphics g) {
        // This super call is required!
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;

        // Fill the whole panel black first so any letterbox area around the
        // scaled map is solid black.
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, getWidth(), getHeight());

        // Visible play area excludes the bottom WASD/MOUSE bar.
        int barH = bottomBar != null ? bottomBar.getHeight() : 0;
        int viewW = getWidth();
        int viewH = getHeight() - barH;

        // Scale the whole map to fit the view and center it. Use nearest-neighbor
        // so the pixel art stays sharp when scaled.
        updateView(viewW, viewH);
        Object interp = g2.getRenderingHint(
                RenderingHints.KEY_INTERPOLATION);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // Save the original transform so the world drawing (and Swing's SOUTH
        // bar) is painted in screen coordinates afterward.
        AffineTransform original = g2.getTransform();
        g2.translate(offsetX, offsetY);
        g2.scale(scale, scale);

        // Blit the pre-rendered map image (drawn once at scale 1) instead of
        // re-filling every tile this frame; the single scaled image has no
        // seams. Sprites, guide and hitbox render on top of the terrain.
        if (mapImage != null) {
            g2.drawImage(mapImage, 0, 0, null);
        }
        // Loop through sprites and call draw on each.
        for (int i = 0; i < sprites.size(); i++) {
            Sprite s = sprites.get(i);
            s.draw(g2, s.getX(), s.getY(), getWidth(), getHeight());
        }
        // Draw every live enemy (sprite + red hitbox outline). Enemies live in
        // the Game and follow their own A* chase paths; the panel only renders.
        for (Enemy enemy : game.getEnemies()) {
            enemy.draw(g2);
        }
        // In MOUSE mode, draw a straight guide from the player to the clicked
        // target so the player sees where they are heading (no path finding).
        if (game.getMode() == Game.ControlMode.MOUSE && game.isHasTarget()) {
            drawMouseGuide(g2);
        }
        // Debug: outline the player's collision box on top of everything.
        drawDebugHitbox(g2);

        // Restore the prior transform (and interpolation hint) so Swing's own
        // components paint normally in screen coordinates.
        g2.setTransform(original);
        if (interp != null) {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interp);
        }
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
