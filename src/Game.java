import java.util.ArrayList;
import java.util.List;

public class Game {
    // How the player is steered: keyboard (WASD) or click-to-move (MOUSE).
    public enum ControlMode {
        WASD, MOUSE
    }

    private Player player;
    // The world whose solid tiles (TileType.WALL) block movement. Game owns the
    // collision rule: after an actor moves, if its hitbox overlaps a wall tile
    // the move is undone. Null means free movement with no collision.
    private GameMap map;

    // Every live enemy. Game is the single owner of this list; the panel reads
    // it (getEnemies) to draw them and the simulation advances them each tick.
    private final List<Enemy> enemies = new ArrayList<>();

    // True for the tick in which any enemy's hitbox overlapped the player's.
    // Recomputed every update so the panel can flash/track a "hit" event.
    private boolean touched = false;

    // Current steering scheme (defaults to keyboard so behavior is unchanged).
    private ControlMode mode = ControlMode.WASD;
    // Where the player is heading in MOUSE mode; targetX/targetY are the final
    // clicked destination (they also drive the guide line). The A* route is
    // owned by playerFollower, the same PathFollower the enemies use to chase.
    private double targetX;
    private double targetY;
    private boolean hasTarget = false;
    private final PathFollower playerFollower = new PathFollower();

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

    // The live enemies, for the panel to render and for tests to inspect.
    public List<Enemy> getEnemies() {
        return this.enemies;
    }

    // Registers an enemy with the simulation. Returns it for convenience.
    public Enemy addEnemy(Enemy enemy) {
        enemies.add(enemy);
        return enemy;
    }

    // True if an enemy is currently overlapping the player this tick.
    public boolean isTouched() {
        return this.touched;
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

    // Records a click-to-move destination (panel/world pixel coordinates) and
    // hands it to the player's PathFollower, which plans the A* route on its
    // next update tick.
    public void setMouseTarget(double x, double y) {
        this.targetX = x;
        this.targetY = y;
        this.hasTarget = true;
        playerFollower.setGoal(x, y);
    }

    /*
     * Runs one tick of the game.
     * Called continuously by the GamePanel timer (not tied to key presses),
     * so the game never pauses when the player is idle.
     *
     * Order: (1) move the player, (2) advance every enemy (each chases via its
     * own PathFollower), (3) resolve collisions. Enemy path-following already
     * avoids walls internally (PathFollower's save/move/restore), so here we
     * only roll the player back out of walls it might have entered this tick
     * and record whether any enemy made contact.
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
            // The player follows the A* route through the shared PathFollower,
            // exactly like the enemies. hasTarget tracks whether a route is
            // still being walked.
            if (hasTarget) {
                playerFollower.update(map, player, moveDt);
                hasTarget = playerFollower.hasGoal();
            }
        } else {
            player.movePlayer(xChange, yChange, moveDt);
            // Undo the move if it pushed the player into a wall.
            if (map != null && map.collidesWithSolid(player.getHitbox())) {
                player.movePlayer(-xChange, -yChange, moveDt);
            }
        }

        // Advance enemies (each chases the player with its own PathFollower) and
        // detect contact. A touched flag is raised if any enemy box overlaps the
        // player's box on this tick.
        touched = false;
        for (Enemy enemy : enemies) {
            enemy.update(map, player, dt);
            if (player.getHitbox().overlaps(enemy.getHitbox())) {
                touched = true;
            }
        }
    }

}
