public class Game {
    // How the player is steered: keyboard (WASD) or click-to-move (MOUSE).
    public enum ControlMode {
        WASD, MOUSE
    }

    private Player player;
    // The world whose solid tiles (TileType.WALL) block movement. Game owns the
    // collision rule: after the player moves, if its hitbox overlaps a wall
    // tile the move is undone. Null means free movement with no collision.
    private GameMap map;
    // private int level;
    // private Projectile projectile;
    // private String status;

    // Current steering scheme (defaults to keyboard so behavior is unchanged).
    private ControlMode mode = ControlMode.WASD;
    // Where the player is heading in MOUSE mode; only used when hasTarget.
    private double targetX;
    private double targetY;
    private boolean hasTarget = false;

    public Game(Player player) {
        this.player = player;
    }

    // Builds a game whose movement is bounded by a tile map's solid cells.
    public Game(Player player, GameMap map) {
        this.player = player;
        this.map = map;
    }

    public Player getPlayer() {
        return  this.player;
    }

    // Getters the GamePanel uses to render the mouse-move guide line.
    public ControlMode getMode() {
        return this.mode;
    }

    public boolean isHasTarget() {
        return this.hasTarget;
    }

    public double getTargetX() {
        return this.targetX;
    }

    public double getTargetY() {
        return this.targetY;
    }

    // Switches the steering scheme. Clearing any pending target so a stale
    // click doesn't keep moving the player after the mode changes.
    public void setMode(ControlMode mode) {
        this.mode = mode;
        this.hasTarget = false;
    }

    // Records a click-to-move destination (panel/world pixel coordinates).
    public void setMouseTarget(double x, double y) {
        this.targetX = x;
        this.targetY = y;
        this.hasTarget = true;
    }

    /*
     * Runs one tick of the game.
     * Called continuously by the GamePanel timer (not tied to key presses),
     * so the game never pauses when the player is idle.
     *
     * The player performs its own movement; Game adds the collision rule. After
     * a move is applied, we ask the map whether the player's hitbox now overlaps
     * any solid (WALL) tile (GameMap.collidesWithSolid, which uses
     * Hitbox.overlaps against each wall tile's hitbox). If it does, that
     * movement is rolled back, so the player can't move into or through walls.
     */
    public void update(double dt, int xChange, int yChange) {
        // Effective speed = baseSpeed * terrain factor. The factor is chosen
        // every frame from the single tile under the player's CENTER: standing
        // in a RIVER halves speed (0.5), any other tile is full speed (1.0).
        // baseSpeed itself is never altered here, so leaving the river restores
        // full speed automatically on the next frame (no "exit river" logic).
        double factor = 1.0;
        if (map != null) {
            int tile = map.getTileSize();
            int row = (int) Math.floor(player.getY() / tile);
            int col = (int) Math.floor(player.getX() / tile);
            if (map.inBounds(row, col)
                    && map.getTile(row, col) == TileType.RIVER) {
                factor = 0.5;
            }
        }
        // Scaling the timestep scales the per-frame move (baseSpeed * moveDt)
        // by the terrain factor without changing baseSpeed.
        double moveDt = dt * factor;

        if (mode == ControlMode.MOUSE) {
            if (hasTarget) {
                double startX = player.getX();
                double startY = player.getY();
                boolean moving = player.moveTowards(targetX, targetY, moveDt);
                // Undo the move if it pushed the player into a wall.
                if (map != null && map.collidesWithSolid(player.getHitbox())) {
                    player.moveTowards(startX, startY, moveDt);
                }
                if (!moving) {
                    hasTarget = false;
                }
            }
        } else {
            player.movePlayer(xChange, yChange, moveDt);
            // Undo the move if it pushed the player into a wall.
            if (map != null && map.collidesWithSolid(player.getHitbox())) {
                player.movePlayer(-xChange, -yChange, moveDt);
            }
        }
    }

}
