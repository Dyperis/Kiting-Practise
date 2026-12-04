public class Game {
    // How the player is steered: keyboard (WASD) or click-to-move (MOUSE).
    public enum ControlMode {
        WASD, MOUSE
    }

    private Player player;
    // private int level;
    // private Map map;
    // private Projectile projectile;
    // private String status;
    // private 

    // Current steering scheme (defaults to keyboard so behavior is unchanged).
    private ControlMode mode = ControlMode.WASD;
    // Where the player is heading in MOUSE mode; only used when hasTarget.
    private double targetX;
    private double targetY;
    private boolean hasTarget = false;

    public Game(Player player) {
        this.player = player;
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
     * In WASD mode, xChange/yChange (-1/0/1) drive the player and no mouse
     * target is used. In MOUSE mode, the player heads in a straight line
     * toward the last clicked point (no path finding); when it arrives, the
     * target is cleared and the player stops until the next click.
     * Negative WASD values move the player backward (left/up).
     */
    public void update(double dt, int xChange, int yChange) {
        if (mode == ControlMode.MOUSE) {
            if (hasTarget) {
                boolean moving = player.moveTowards(targetX, targetY, dt);
                if (!moving) {
                    hasTarget = false;
                }
            }
        } else {
            player.movePlayer(xChange, yChange, dt);
        }
    }

}
