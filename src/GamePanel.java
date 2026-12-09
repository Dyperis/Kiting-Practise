import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;

/**
 * GamePanel class
 * A class that extends JPanel
 * Constructor sets background color, initializes the sprite array, wires WASD
 * input to the Game, offers a WASD/MOUSE control-mode toggle at the bottom,
 * and starts a continuous animation/game timer. The title screen carries the
 * game's goal, controls and a Graphics2D-drawn "How to play (H)" page, and
 * Esc opens a Graphics2D pause popup (Resume / Restart level / Restart game /
 * Quit) that reacts to both its key bindings and mouse clicks.
 *
 * @author Dang Phan
 * @version December 8, 2026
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

    // ---- Player attack (homing arrow) --------------------------------------
    // Draw scale of the arrow sprite: 32x32 painted at 2x, like the other
    // sprites in this project.
    private static final int ARROW_SCALE = 2;
    // The arrow texture (assets/PlayerArrow.png, points right), loaded once at
    // construction. Null if the file is missing, in which case arrows just
    // aren't drawn.
    private BufferedImage arrowImage;
    // Draw scale of the enemy ice-ball sprite (same 2x as the other sprites).
    private static final int ICE_BALL_SCALE = 2;
    // The ice-ball texture (assets/EnemyIceBall.png), loaded once at
    // construction. Null if missing, in which case ice-balls aren't drawn.
    private BufferedImage iceBallImage;
    // Draw scale of the boost sprites: 32x32 textures at 1x, i.e. one tile,
    // so a ground boost reads as a pickup on the grid.
    private static final int BOOST_SCALE = 1;
    // The boost textures, loaded once at construction (null if missing, in
    // which case that boost type isn't drawn). Keyed by Boost.Type; HEAL, GHOST,
    // RAGE, DASH and FLASH exist so far, and later boosts add entries here.
    private BufferedImage healImage;
    private BufferedImage ghostImage;
    private BufferedImage rageImage;
    private BufferedImage dashImage;
    private BufferedImage flashImage;
    // Terrain tile textures (each 32x32, matching the tile size), loaded once at
    // construction. When one is missing, drawMap falls back to that tile's color.
    private BufferedImage groundImage;
    private BufferedImage wallImage;
    private BufferedImage riverImage;
    private BufferedImage bushImage;
    // The most recent mouse position in panel (screen) coordinates, tracked by
    // a MouseMotionListener. The attack key converts it to map coordinates
    // with the same offset/scale undo the click-to-move handler uses.
    private int mouseScreenX;
    private int mouseScreenY;

    // Bottom control-mode toggle (WASD vs MOUSE). This bar is ONLY for
    // switching the control scheme; all menu-like UI (title buttons, the
    // pause popup) is drawn with Graphics2D instead.
    private JButton wasdButton;
    private JButton mouseButton;
    // The SOUTH bar itself, kept so the view can subtract its height and
    // avoid hiding the map behind it.
    private JComponent bottomBar;

    // True while the TITLE screen shows its How to play page. This is a
    // panel-local sub-view of GameState.TITLE (not a Game state): it is
    // opened by the drawn "How to play (H)" button or the H key and closed
    // by Esc / H, returning to the title. No simulation runs while TITLE.
    private boolean howToPlayOpen = false;
    // Screen rectangle of the title's "How to play (H)" button, recorded by
    // drawTitle on every paint so the mouse handler can hit-test clicks.
    private final Rectangle howToButtonRect = new Rectangle();

    // The pause popup's option labels; index also fixes each option's action
    // (see choosePauseOption). The popup is drawn with Graphics2D while
    // GameState.PAUSED and works by key (Esc/L/G/Q) and by click.
    private static final String[] PAUSE_OPTIONS = {
        "Resume (Esc)", "Restart level (L)", "Restart game (G)", "Quit (Q)"
    };
    // Screen rectangles of the options from the last painted pause menu,
    // recorded by drawPauseMenu so the mouse handler can hit-test clicks.
    private final Rectangle[] pauseOptionRects =
            new Rectangle[PAUSE_OPTIONS.length];

    // Scale-to-fit transform recomputed every paint: the whole map is shrunk/
    // enlarged to fit the view (panel minus the bottom bar) and centered in it.
    // Game logic always stays in map pixels (32 px tiles); only the drawing is
    // scaled. offsetX/offsetY are the top-left of the scaled map within the
    // view; scale is the uniform factor applied to both axes.
    private double scale = 1.0;
    private double offsetX;
    private double offsetY;

    /**
     * Constructs the play-area panel: sets the background color, initializes the
     * sprite list, wires WASD/mouse input and the control-mode toggle to the
     * Game, and starts a continuous animation/game timer.
     *
     * @param color the background color of the panel
     * @param game  the simulation this panel renders and feeds input to
     */
    public GamePanel(Color color, Game game) {
        this.game = game;
        sprites = new ArrayList<>();
        setFocusable(true);
        setBackground(color);
        // BorderLayout so the play area fills the panel and the control-mode
        // toggle sits pinned along the bottom edge.
        setLayout(new BorderLayout());

        // Clicking the panel grabs keyboard focus so WASD keeps working even
        // if focus is lost (e.g. after alt-tabbing back to the window). The
        // same click also drives the drawn UIs (title button, pause options)
        // and, in MOUSE mode, becomes a move target.
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                if (game.getState() == Game.GameState.TITLE) {
                    // Title screen: the only clickable is the drawn
                    // "How to play (H)" button (nothing while its page is up).
                    if (!howToPlayOpen
                            && howToButtonRect.contains(e.getPoint())) {
                        howToPlayOpen = true;
                    }
                    return;
                }
                if (game.getState() == Game.GameState.PAUSED) {
                    // Pause popup: hit-test each option box in screen coords.
                    for (int i = 0; i < pauseOptionRects.length; i++) {
                        Rectangle r = pauseOptionRects[i];
                        if (r != null && r.contains(e.getPoint())) {
                            choosePauseOption(i);
                            return;
                        }
                    }
                    return;
                }
                if (game.getMode() == Game.ControlMode.MOUSE) {
                    // The drawing is scaled and centered via scale/offset, so
                    // undo that transform to turn the screen click back into a
                    // world (map-pixel) coordinate to head toward.
                    game.setMouseTarget((e.getX() - offsetX) / scale,
                            (e.getY() - offsetY) / scale);
                }
            }
        });

        // Track the last mouse position (panel coordinates) so the attack key
        // knows where the cursor is aiming between clicks.
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                mouseScreenX = e.getX();
                mouseScreenY = e.getY();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                mouseScreenX = e.getX();
                mouseScreenY = e.getY();
            }
        });

        // Load the arrow texture once (tolerates a missing file).
        try {
            arrowImage = ImageIO.read(new File("assets/PlayerArrow.png"));
        } catch (IOException e) {
            arrowImage = null;
        }
        // Load the enemy ice-ball texture once (tolerates a missing file).
        try {
            iceBallImage = ImageIO.read(new File("assets/EnemyIceBall.png"));
        } catch (IOException e) {
            iceBallImage = null;
        }
        // Load the boost textures once (tolerate missing files).
        try {
            healImage = ImageIO.read(new File("assets/Heal.png"));
        } catch (IOException e) {
            healImage = null;
        }
        try {
            ghostImage = ImageIO.read(new File("assets/Ghost.png"));
        } catch (IOException e) {
            ghostImage = null;
        }
        try {
            rageImage = ImageIO.read(new File("assets/Rage.png"));
        } catch (IOException e) {
            rageImage = null;
        }
        try {
            dashImage = ImageIO.read(new File("assets/Dash.png"));
        } catch (IOException e) {
            dashImage = null;
        }
        try {
            flashImage = ImageIO.read(new File("assets/Flash.png"));
        } catch (IOException e) {
            flashImage = null;
        }
        // Load the terrain tile textures once (each 32x32, tolerating missing
        // files). drawMap paints these instead of flat colors; when one is null
        // that tile falls back to its original color.
        try {
            groundImage = ImageIO.read(new File("assets/Ground.png"));
        } catch (IOException e) {
            groundImage = null;
        }
        try {
            wallImage = ImageIO.read(new File("assets/Wall.png"));
        } catch (IOException e) {
            wallImage = null;
        }
        try {
            riverImage = ImageIO.read(new File("assets/Water.png"));
        } catch (IOException e) {
            riverImage = null;
        }
        try {
            bushImage = ImageIO.read(new File("assets/Bush.png"));
        } catch (IOException e) {
            bushImage = null;
        }

        // Listen for WASD input (plus Esc pause/quit and the menu keys) so the
        // player can be controlled.
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int code = e.getKeyCode();
                // The How to play page is a title sub-view: Esc (or H) closes
                // it back to the title and nothing else is processed while open.
                if (howToPlayOpen) {
                    if (code == KeyEvent.VK_ESCAPE || code == KeyEvent.VK_H) {
                        howToPlayOpen = false;
                    }
                    return;
                }
                // Esc: pause while PLAYING, resume while PAUSED; everywhere
                // else (title, cleared banner, defeat, victory) it quits.
                if (code == KeyEvent.VK_ESCAPE) {
                    if (game.getState() == Game.GameState.PLAYING
                            || game.getState() == Game.GameState.PAUSED) {
                        game.togglePause();
                    } else {
                        System.exit(0);
                    }
                }
                if (code == KeyEvent.VK_F) {
                    toggleMaximized();
                }
                // H on the title screen opens the How to play page.
                if (code == KeyEvent.VK_H
                        && game.getState() == Game.GameState.TITLE) {
                    howToPlayOpen = true;
                }
                // Level flow: Enter begins the run from the TITLE screen and
                // also starts a new game from DEFEAT/VICTORY; R retries the
                // current level after a defeat or restarts after a victory.
                // Game ignores these keys in every other state.
                if (code == KeyEvent.VK_ENTER) {
                    game.onEnterPressed();
                }
                if (code == KeyEvent.VK_R) {
                    game.onRPressed();
                }
                // N: skip to the next level while PLAYING (testing/grading shortcut).
                if (code == KeyEvent.VK_N) {
                    game.onNPressed();
                }
                // Pause popup options by key (Game gates restarts to PAUSED):
                // L restarts the current level, G restarts the whole run.
                if (code == KeyEvent.VK_L) {
                    game.restartLevel();
                }
                if (code == KeyEvent.VK_G) {
                    game.restartGame();
                }
                // Q quits, but only from the pause popup so it never clashes
                // with gameplay keys.
                if (code == KeyEvent.VK_Q
                        && game.getState() == Game.GameState.PAUSED) {
                    System.exit(0);
                }
                // Attack: A in MOUSE mode (movement is the mouse there), Space
                // in WASD mode (where A is the left-movement key).
                if (code == attackKey()) {
                    attackNow();
                }
                // Boost use: 1/2/3 trigger the boost held in that slot (Game
                // ignores empty slots and non-PLAYING states).
                if (code == KeyEvent.VK_1) {
                    useBoostNow(0);
                }
                if (code == KeyEvent.VK_2) {
                    useBoostNow(1);
                }
                if (code == KeyEvent.VK_3) {
                    useBoostNow(2);
                }
                handleKey(code, true);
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
            repaint();
        }).start();
    }

    /*
     * A row of two buttons that asks the player which control scheme they
     * want: WASD (keyboard) or MOUSE (click-to-move). Selecting one updates
     * the Game's mode and the visual feedback, then returns keyboard focus
     * to the panel so WASD keeps working after a mouse click. The bar holds
     * ONLY these mode buttons; the how-to-play entry point lives on the
     * title screen as a Graphics2D-drawn button instead.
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

    /*
     * Runs the action for pause-menu option {@code index}: 0 resumes, 1
     * restarts the current level, 2 restarts the whole run from stage 1,
     * 3 quits. Reached from the popup's key bindings (Esc/L/G/Q) and from
     * clicking its option boxes.
     */
    private void choosePauseOption(int index) {
        switch (index) {
            case 0:
                game.togglePause();
                break;
            case 1:
                game.restartLevel();
                break;
            case 2:
                game.restartGame();
                break;
            case 3:
                System.exit(0);
                break;
            default:
                break;
        }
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

    /**
     * Registers the tile grid to paint as the world background and bakes it
     * into mapImage. The image only changes with the map, so it is rebuilt
     * here (not every frame).
     *
     * @param map the {@link GameMap} to draw as the world background
     */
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
     * using a switch on the cell's TileType, draws that terrain's 32x32 texture
     * (assets/Wall.png, Water.png, Ground.png, Bush.png) into the tile square.
     * If a texture failed to load, the tile falls back to its original solid
     * color so the map still reads correctly. Tiles are axis-aligned squares of
     * size GameMap.getTileSize() starting at the panel's top-left. If no map has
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

                // Pick the texture and a fallback color for this tile by
                // switching on its type.
                BufferedImage tex;
                Color fallback;
                switch (gameMap.getTile(r, c)) {
                    case RIVER:
                        tex = riverImage;
                        fallback = new Color(52, 120, 190); // water blue
                        break;
                    case WALL:
                        tex = wallImage;
                        fallback = new Color(70, 70, 78);   // stone gray
                        break;
                    case BUSH:
                        tex = bushImage;
                        fallback = new Color(28, 92, 40);   // dense green
                        break;
                    case GROUND:
                    default:
                        tex = groundImage;
                        fallback = new Color(60, 140, 70);  // open grass
                        break;
                }
                if (tex != null) {
                    g2.drawImage(tex, x, y, tileSize, tileSize, null);
                } else {
                    g2.setColor(fallback);
                    g2.fillRect(x, y, tileSize, tileSize);
                }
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

    /**
     * Adds a sprite to the panel so it is drawn on every repaint.
     *
     * @param s the {@link Sprite} to add
     */
    public void addSprite(Sprite s) {
        this.sprites.add(s);
    }

    // The key that fires the attack in the current control mode: A while in
    // MOUSE mode, Space while in WASD mode (A moves left there).
    private int attackKey() {
        return game.getMode() == Game.ControlMode.MOUSE
                ? KeyEvent.VK_A : KeyEvent.VK_SPACE;
    }

    // Fires the player's attack, converting the last tracked mouse position
    // from panel (screen) pixels to map pixels with the same transform undo
    // the click-to-move handler uses. All firing rules live in Game.
    private void attackNow() {
        game.tryAttack((mouseScreenX - offsetX) / scale,
                (mouseScreenY - offsetY) / scale);
    }

    // Uses the boost in held slot {@code slot}, passing the cursor in map
    // pixels (same screen-to-map conversion as attackNow). All use rules
    // (state gate, empty slot, effect) live in Game.
    private void useBoostNow(int slot) {
        game.useBoost(slot, (mouseScreenX - offsetX) / scale,
                (mouseScreenY - offsetY) / scale);
    }

    /*
     * Paints every in-flight arrow. The caller's transform is already the
     * world-space scale-to-fit one, so arrows draw directly in map pixels.
     * Each 32x32 texture points right; it is painted at 2x, centered on the
     * arrow's position and rotated by atan2(dy, dx) toward its target so the
     * tip always leads. The rotation happens around the arrow's center:
     * translate there, rotate, then draw the sprite offset by half its size.
     */
    private void drawArrows(Graphics2D g2) {
        if (arrowImage == null) {
            return;
        }
        java.util.List<Arrow> arrows = game.getArrows();
        int w = arrowImage.getWidth() * ARROW_SCALE;
        int h = arrowImage.getHeight() * ARROW_SCALE;
        for (int i = 0; i < arrows.size(); i++) {
            Arrow arrow = arrows.get(i);
            double dx = arrow.getTarget().getX() - arrow.getX();
            double dy = arrow.getTarget().getY() - arrow.getY();
            AffineTransform saved = g2.getTransform();
            g2.translate(arrow.getX(), arrow.getY());
            g2.rotate(Math.atan2(dy, dx));
            g2.drawImage(arrowImage, -w / 2, -h / 2, w, h, null);
            g2.setTransform(saved);
        }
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

        // Mirror the Game's current level map. The panel holds no level knowledge
        // of its own; whenever the Game swaps maps (a level load), the cached
        // raster is rebaked here so the new terrain is drawn. Cheap identity
        // check, so it does nothing on the many frames the map is unchanged.
        if (game.getMap() != gameMap) {
            setGameMap(game.getMap());
        }

        // Fill the whole panel black first so any letterbox area around the
        // scaled map is solid black.
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, getWidth(), getHeight());

        // Home screen: while TITLE, draw only the menu (in screen space) over the
        // black background and skip the world transform, sprites, HUD and banner.
        // The How to play page is a sub-view of the title, drawn the same way.
        if (game.getState() == Game.GameState.TITLE) {
            if (howToPlayOpen) {
                drawHowToPlay(g2);
            } else {
                drawTitle(g2);
            }
            return;
        }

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
        // Loop through sprites and call draw on each. While the player is
        // concealed in a bush, the player sprite is painted at 50% alpha so the
        // hiding is visible on screen; every other sprite (and all enemies) draw
        // fully opaque as usual.
        // The player now draws itself (idle / walk flipbook + facing) at its own
        // x/y. While concealed in a bush it is painted at 50% alpha; the red
        // debug hitbox and enemy sprites below are unchanged.
        boolean playerHidden = game.isPlayerHidden();
        AlphaComposite opaque = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f);
        AlphaComposite faded = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f);
        Player player = game.getPlayer();
        if (playerHidden) {
            g2.setComposite(faded);
        }
        player.draw(g2);
        if (playerHidden) {
            g2.setComposite(opaque);
        }
        // Draw every live enemy (sprite + red hitbox outline). Enemies live in
        // the Game and follow their own A* chase paths; the panel only renders.
        for (int i = 0; i < game.getEnemies().size(); i++) {
            Enemy enemy = game.getEnemies().get(i);
            enemy.draw(g2);
        }
        // Draw every in-flight homing arrow, rotated to face its target.
        drawArrows(g2);
        // Draw every in-flight enemy ice-ball (homing on the player).
        drawIceBalls(g2);
        // Draw every boost lying on the ground (pickup sprites).
        drawBoosts(g2);
        // In MOUSE mode, draw a straight guide from the player to the clicked
        // target so the player sees where they are heading (no path finding).
        if (game.getMode() == Game.ControlMode.MOUSE && game.isHasTarget()) {
            drawMouseGuide(g2);
        }
        // Debug: outline the player's collision box on top of everything.
        // drawDebugHitbox(g2);

        // Restore the prior transform (and interpolation hint) so Swing's own
        // components paint normally in screen coordinates.
        g2.setTransform(original);
        if (interp != null) {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interp);
        }
        // Player HP HUD is drawn in screen space (top-left, fixed size) after the
        // world transform is undone.
        drawPlayerHealthHud(g2);
        // Held-boost slot HUD (keys 1/2/3) in screen space, below the HP bar.
        drawBoostHud(g2);
        // "Stage N / 3" counter, top-center in screen space, next to the HP bar,
        // shown while PLAYING and while PAUSED (the popup draws over it).
        if (game.getState() == Game.GameState.PLAYING
                || game.getState() == Game.GameState.PAUSED) {
            drawStageCounter(g2);
        }
        // Centered level-flow banner (cleared / defeat / victory), also in
        // screen space, painted outside the scaled world transform.
        drawStateOverlay(g2);
        // Pause popup (drawn with Graphics2D, not a Swing dialog) on top of
        // the frozen world; only visible while PAUSED.
        if (game.getState() == Game.GameState.PAUSED) {
            drawPauseMenu(g2);
        }
    }

    /*
     * Returns the banner lines for the current level-flow state, or null when
     * no banner is drawn (PLAYING, and PAUSED which has its own popup). Kept in
     * one place so drawStateOverlay stays simple. DEFEAT and VICTORY explain
     * the retry / new-game keys (R and Enter, both handled in Game).
     */
    private String[] stateMessages() {
        switch (game.getState()) {
            case LEVEL_CLEARED:
                return new String[] {
                    "Level " + game.getLevelNumber() + " cleared"
                };
            case DEFEAT:
                return new String[] {
                    "You ran out of HP on stage " + game.getLevelNumber() + ".",
                    "R: retry stage " + game.getLevelNumber()
                            + "   Enter: new game from stage 1"
                };
            case VICTORY:
                return new String[] {
                    "You cleared all " + Game.LEVELS.length + " stages!",
                    "Enter or R: play again from stage 1"
                };
            case PLAYING:
            case PAUSED:
            default:
                return null;
        }
    }

    /*
     * Paints the centered level-flow banner, if any, in SCREEN space (drawn after
     * the world transform is restored). A translucent rounded box with bold white
     * text sits at the middle of the play area (above the bottom bar) so it stays
     * a fixed size regardless of map scaling. Multi-line banners (defeat, victory)
     * are stacked and each line is centered. Does nothing while PLAYING/PAUSED.
     */
    private void drawStateOverlay(Graphics2D g2) {
        String[] messages = stateMessages();
        if (messages == null) {
            return;
        }
        int barH = bottomBar != null ? bottomBar.getHeight() : 0;
        int cx = getWidth() / 2;
        int cy = (getHeight() - barH) / 2;

        Object AA = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        g2.setFont(getFont().deriveFont(Font.BOLD, 28f));
        FontMetrics fm = g2.getFontMetrics();
        final int lineGap = 8;
        int tw = 0;
        for (int i = 0; i < messages.length; i++) {
            int w = fm.stringWidth(messages[i]);
            if (w > tw) {
                tw = w;
            }
        }
        int lineH = fm.getHeight() + lineGap;
        int th = lineH * messages.length - lineGap;
        final int padX = 24;
        final int padY = 14;
        int boxX = cx - tw / 2 - padX;
        int boxY = cy - th / 2 - padY;
        int boxW = tw + padX * 2;
        int boxH = th + padY * 2;

        g2.setColor(new Color(0, 0, 0, 200));
        g2.fillRoundRect(boxX, boxY, boxW, boxH, 16, 16);
        g2.setColor(Color.WHITE);
        g2.drawRoundRect(boxX, boxY, boxW, boxH, 16, 16);
        int textY = cy - th / 2 + fm.getAscent();
        for (int i = 0; i < messages.length; i++) {
            String line = messages[i];
            g2.drawString(line, cx - fm.stringWidth(line) / 2, textY + i * lineH);
        }

        if (AA != null) {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, AA);
        }
    }

    // Paints the home screen while state is TITLE, entirely in SCREEN space (the
    // world transform is never applied and nothing simulates). Shows the game
    // name, the goal, the control hints and "Press Enter to start", all centered
    // and laid out as one block that is vertically centered in the play area,
    // then the drawn "How to play (H)" button (rounded box + text, not a Swing
    // JButton) under the Enter line with a gap. The button's rectangle is
    // recorded in howToButtonRect so mousePressed can open the How to play page;
    // the H key does the same.
    private void drawTitle(Graphics2D g2) {
        int barH = bottomBar != null ? bottomBar.getHeight() : 0;
        int cx = getWidth() / 2;

        Object AA = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(Color.WHITE);

        // Each line is centered on the same x but has its own size/font. The
        // two last control hints share one line (spaced apart) so they stay
        // readable without overlap. Indexed loops only.
        String[] lines = {
            "Kiting Trainer",
            "There are 3 stages, kill all enemies on each stages to pass",
            "WASD to move, or MOUSE mode: click to walk",
            "Aim with the mouse cursor on an enemy, A (MOUSE mode) / Space (WASD) to shoot",
            "1 / 2 / 3: use a power boost (walk over one to pick it up)",
            "N: skip to the next stage      Esc: pause",
            "Press Enter to start"
        };
        float[] sizes = { 48f, 20f, 18f, 18f, 18f, 18f, 26f };
        final int gap = 9;
        final int btnH = 44;
        final int btnGap = 28;

        // Pass 1: measure every line so the whole block (text + button) can be
        // vertically centered and nothing overlaps at any window size.
        Font[] fonts = new Font[lines.length];
        FontMetrics[] fms = new FontMetrics[lines.length];
        int total = 0;
        for (int i = 0; i < lines.length; i++) {
            fonts[i] = getFont().deriveFont(Font.BOLD, sizes[i]);
            g2.setFont(fonts[i]);
            fms[i] = g2.getFontMetrics();
            int lineGap = (i == 0) ? gap + 14 : gap;
            total += fms[i].getHeight() + lineGap;
        }
        total += btnGap + btnH + btnGap;

        // Pass 2: draw from the centered top downward.
        int y = ((getHeight() - barH) - total) / 2;
        for (int i = 0; i < lines.length; i++) {
            g2.setFont(fonts[i]);
            String line = lines[i];
            g2.drawString(line, cx - fms[i].stringWidth(line) / 2,
                    y + fms[i].getAscent());
            int lineGap = (i == 0) ? gap + 14 : gap;
            y += fms[i].getHeight() + lineGap;
        }

        // The How to play button, spaced clear of the text above and below.
        y += btnGap;
        g2.setFont(getFont().deriveFont(Font.BOLD, 19f));
        FontMetrics bfm = g2.getFontMetrics();
        String btnText = "How to play (H)";
        int btnW = bfm.stringWidth(btnText) + 48;
        howToButtonRect.setBounds(cx - btnW / 2, y, btnW, btnH);
        g2.setColor(new Color(35, 90, 45));
        g2.fillRoundRect(howToButtonRect.x, howToButtonRect.y,
                howToButtonRect.width, howToButtonRect.height, 14, 14);
        g2.setColor(Color.WHITE);
        g2.drawRoundRect(howToButtonRect.x, howToButtonRect.y,
                howToButtonRect.width, howToButtonRect.height, 14, 14);
        g2.drawString(btnText, cx - bfm.stringWidth(btnText) / 2,
                y + (btnH + bfm.getAscent()) / 2 - 2);

        if (AA != null) {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, AA);
        }
    }

    /*
     * Paints the How to play page, a sub-view of the title opened by the drawn
     * "How to play (H)" button or the H key. Screen-space text centered as one
     * block; Esc or H returns to the title (handled in the key listener). It
     * spells out every rule, including Esc = pause and N = skip stage. Indexed
     * loops only.
     */
    private void drawHowToPlay(Graphics2D g2) {
        int barH = bottomBar != null ? bottomBar.getHeight() : 0;
        int cx = getWidth() / 2;

        Object AA = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(Color.WHITE);

        String[] lines = {
            "How to play",
            "",
            "Welcome to Kiting Trainer - a game that helps you practise your kiting mechanics.",
            "There are 3 stages, kill all enemies on each stages to pass.",
            "",
            "WASD to move, or MOUSE mode: click to walk.",
            "Aim with the mouse cursor on an enemy; A (MOUSE mode) / Space (WASD) shoots.",
            "You can't shoot while moving.",
            "1 / 2 / 3: use a power boost (walk over one to pick it up).",
            "",
            "Water halves your speed, walls block movement, bushes hide you (no shooting while hidden).",
            "Power-ups spawn every 5s and despawn after 5s; you can hold up to 3 at a time.",
            "Flash: instant short teleport that can cross walls. Dash: 192 px dash, blocked by walls.",
            "Ghost: 5s +30% speed. Heal: restores 10% HP. Rage: 5s +20% arrow damage.",
            "",
            "Esc: pause (resume / restart / quit). N: skip to the next stage.",
            "",
            "Press Esc or H to go back to the title."
        };
        final int gap = 6;
        Font[] fonts = new Font[lines.length];
        FontMetrics[] fms = new FontMetrics[lines.length];
        int total = 0;
        for (int i = 0; i < lines.length; i++) {
            fonts[i] = getFont().deriveFont(Font.BOLD, (i == 0) ? 34f : 17f);
            g2.setFont(fonts[i]);
            fms[i] = g2.getFontMetrics();
            total += fms[i].getHeight() + gap;
        }
        int y = ((getHeight() - barH) - total) / 2;
        for (int i = 0; i < lines.length; i++) {
            g2.setFont(fonts[i]);
            String line = lines[i];
            if (!line.isEmpty()) {
                g2.drawString(line, cx - fms[i].stringWidth(line) / 2,
                        y + fms[i].getAscent());
            }
            y += fms[i].getHeight() + gap;
        }

        if (AA != null) {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, AA);
        }
    }

    /*
     * Paints the pause popup while Game.GameState.PAUSED, in SCREEN space: a
     * rounded box in the middle of the play area titled "Paused" with the four
     * options (PAUSE_OPTIONS) stacked as clickable rows. Each row's rectangle
     * is recorded in pauseOptionRects so mousePressed can hit-test clicks; the
     * same actions are bound to Esc (resume), L (restart level), G (restart
     * game) and Q (quit) in the key listener. A drawn popup, not a Swing
     * dialog, so the frozen world stays visible behind it.
     */
    private void drawPauseMenu(Graphics2D g2) {
        int barH = bottomBar != null ? bottomBar.getHeight() : 0;
        int cx = getWidth() / 2;
        int cy = (getHeight() - barH) / 2;

        Object AA = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        g2.setFont(getFont().deriveFont(Font.BOLD, 24f));
        FontMetrics fm = g2.getFontMetrics();
        final int pad = 22;
        final int rowH = 40;
        final int rowGap = 10;
        final int rowPadX = 16;
        String title = "Paused";
        int titleW = fm.stringWidth(title);
        int optW = 0;
        for (int i = 0; i < PAUSE_OPTIONS.length; i++) {
            int w = fm.stringWidth(PAUSE_OPTIONS[i]);
            if (w > optW) {
                optW = w;
            }
        }
        int boxW = Math.max(titleW, optW) + rowPadX * 2 + pad * 2;
        int boxH = fm.getHeight() + 14
                + PAUSE_OPTIONS.length * rowH
                + (PAUSE_OPTIONS.length - 1) * rowGap + pad * 2;
        int boxX = cx - boxW / 2;
        int boxY = cy - boxH / 2;

        g2.setColor(new Color(0, 0, 0, 215));
        g2.fillRoundRect(boxX, boxY, boxW, boxH, 18, 18);
        g2.setColor(Color.WHITE);
        g2.drawRoundRect(boxX, boxY, boxW, boxH, 18, 18);
        g2.drawString(title, cx - titleW / 2, boxY + pad + fm.getAscent());

        int rowY = boxY + pad + fm.getHeight() + 14;
        for (int i = 0; i < PAUSE_OPTIONS.length; i++) {
            Rectangle r = pauseOptionRects[i];
            if (r == null) {
                r = new Rectangle();
                pauseOptionRects[i] = r;
            }
            r.setBounds(cx - (optW + rowPadX * 2) / 2, rowY,
                    optW + rowPadX * 2, rowH);
            g2.setColor(new Color(45, 45, 55, 235));
            g2.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
            g2.setColor(Color.WHITE);
            g2.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);
            String label = PAUSE_OPTIONS[i];
            g2.drawString(label, cx - fm.stringWidth(label) / 2,
                    r.y + (rowH + fm.getAscent()) / 2 - 2);
            rowY += rowH + rowGap;
        }

        if (AA != null) {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, AA);
        }
    }

    /*
     * Paints "Stage N / 3" centered at the top of the panel in SCREEN space,
     * next to the HP bar HUD, while PLAYING and PAUSED. A small dark backing
     * box keeps it readable over any terrain.
     */
    private void drawStageCounter(Graphics2D g2) {
        String label = "Stage " + game.getLevelNumber() + " / "
                + Game.LEVELS.length;
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 16f));
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(label);
        int x = (getWidth() - tw) / 2;
        int y = 12;
        g2.setColor(new Color(0, 0, 0, 160));
        g2.fillRect(x - 10, y, tw + 20, fm.getHeight() + 6);
        g2.setColor(Color.WHITE);
        g2.drawString(label, x, y + 3 + fm.getAscent());
    }

    /*
     * Paints every in-flight enemy ice-ball at its position. The caller's
     * transform is the world-space scale-to-fit one, so balls draw in map pixels.
     * The texture (assets/EnemyIceBall.png) is painted at 2x, centered on the
     * ball's position. No rotation: a ball is radially symmetric.
     */
    private void drawIceBalls(Graphics2D g2) {
        if (iceBallImage == null) {
            return;
        }
        java.util.List<IceBall> balls = game.getIceBalls();
        int w = iceBallImage.getWidth() * ICE_BALL_SCALE;
        int h = iceBallImage.getHeight() * ICE_BALL_SCALE;
        for (int i = 0; i < balls.size(); i++) {
            IceBall ball = balls.get(i);
            g2.drawImage(iceBallImage,
                    (int) Math.round(ball.getX()) - w / 2,
                    (int) Math.round(ball.getY()) - h / 2, w, h, null);
        }
    }

    // The texture for a boost type, or null when that type has no image yet.
    private BufferedImage boostTexture(Boost.Type type) {
        switch (type) {
            case HEAL:
                return healImage;
            case GHOST:
                return ghostImage;
            case RAGE:
                return rageImage;
            case DASH:
                return dashImage;
            case FLASH:
                return flashImage;
            default:
                return null;
        }
    }

    /*
     * Paints every boost lying on the ground. The caller's transform is the
     * world-space scale-to-fit one, so boosts draw in map pixels. Each texture
     * (32x32) is painted at 1x, centered on the boost's position. A type with no
     * loaded texture is skipped.
     */
    private void drawBoosts(Graphics2D g2) {
        java.util.List<Boost> boosts = game.getBoosts();
        for (int i = 0; i < boosts.size(); i++) {
            Boost boost = boosts.get(i);
            BufferedImage tex = boostTexture(boost.getType());
            if (tex == null) {
                continue;
            }
            int w = tex.getWidth() * BOOST_SCALE;
            int h = tex.getHeight() * BOOST_SCALE;
            g2.drawImage(tex,
                    (int) Math.round(boost.getX()) - w / 2,
                    (int) Math.round(boost.getY()) - h / 2, w, h, null);
        }
    }

    /*
     * Paints the three held-boost slots (keys 1/2/3) in SCREEN space, just below
     * the HP bar. Each slot is a small box; a filled slot shows its boost texture
     * and a number label, an empty slot shows only the number. To the right of
     * the slots, any active timed boost (Ghost, Rage) is listed with the seconds
     * remaining on its effect (e.g. "Ghost 3.2s"); the labels only appear while
     * the effect is running.
     */
    private void drawBoostHud(Graphics2D g2) {
        final int size = 40;
        final int x = 12;
        final int y = 40;
        final int gap = 8;

        Object AA = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 11f));
        for (int slot = 0; slot < 3; slot++) {
            int sx = x + slot * (size + gap);
            g2.setColor(new Color(0, 0, 0, 160));
            g2.fillRect(sx, y, size, size);
            g2.setColor(Color.WHITE);
            g2.drawRect(sx, y, size, size);
            Boost boost = game.getHeldBoost(slot);
            if (boost != null) {
                BufferedImage tex = boostTexture(boost.getType());
                if (tex != null) {
                    g2.drawImage(tex, sx + 2, y + 2, size - 4, size - 4, null);
                }
            }
            g2.drawString(String.valueOf(slot + 1), sx + 3, y + size - 4);
        }

        // Active timed effects, listed to the right of the slots. Each shows the
        // boost icon and "Name N.Ns" (one decimal) while its Game timer runs.
        int effectX = x + 3 * (size + gap);
        int effectY = y + 14;
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 13f));
        g2.setColor(Color.WHITE);
        double ghostLeft = game.getGhostTimeRemaining();
        if (ghostLeft > 0) {
            if (ghostImage != null) {
                g2.drawImage(ghostImage, effectX, effectY - 12, 14, 14, null);
            }
            g2.drawString("Ghost " + oneDecimal(ghostLeft) + "s", effectX + 18, effectY);
            effectY += 20;
        }
        double rageLeft = game.getRageTimeRemaining();
        if (rageLeft > 0) {
            if (rageImage != null) {
                g2.drawImage(rageImage, effectX, effectY - 12, 14, 14, null);
            }
            g2.drawString("Rage " + oneDecimal(rageLeft) + "s", effectX + 18, effectY);
        }

        if (AA != null) {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, AA);
        }
    }

    // Formats a number to one decimal place without depending on the default
    // locale (so HUD labels always read like "3.2", never "3,2").
    private static String oneDecimal(double value) {
        return String.valueOf(Math.round(value * 10.0) / 10.0);
    }

    /*
     * Paints the player's health bar and numeric HP in the top-left corner of the
     * panel, in SCREEN space (drawn after the world transform is restored so it
     * stays a fixed size regardless of map scaling). A dark backing box with a
     * green-to-red fill shows the fraction of health remaining, plus an "HP x / y"
     * label centered on the bar.
     */
    private void drawPlayerHealthHud(Graphics2D g2) {
        Player p = game.getPlayer();
        if (p == null) {
            return;
        }
        final int x = 12;
        final int y = 12;
        final int w = 200;
        final int h = 20;
        double frac = (p.getMaxHealth() > 0)
                ? (double) p.getHealth() / p.getMaxHealth() : 0.0;
        if (frac < 0) {
            frac = 0;
        }
        if (frac > 1) {
            frac = 1;
        }

        Object AA = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Dark backing box.
        g2.setColor(new Color(0, 0, 0, 190));
        g2.fillRect(x, y, w, h);
        // Fill shifts green (full) -> red (empty) as health drops.
        int red = (int) Math.round(255 * (1 - frac));
        int green = (int) Math.round(40 + 180 * frac);
        g2.setColor(new Color(red, green, 60));
        g2.fillRect(x, y, (int) Math.round(w * frac), h);
        // Border + centered numeric label.
        g2.setColor(Color.WHITE);
        g2.drawRect(x, y, w, h);
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 13f));
        String label = "HP " + p.getHealth() + " / " + p.getMaxHealth();
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(label, x + (w - fm.stringWidth(label)) / 2,
                y + (h + fm.getAscent()) / 2 - 2);

        if (AA != null) {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, AA);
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
