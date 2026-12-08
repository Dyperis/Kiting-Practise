import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Player class
 * The player-controlled character: it owns its position, base speed, hit points,
 * collision box (24x30), and the idle/walk flipbook plus facing used for drawing.
 * It only stores state and moves itself; {@link Game} decides when it takes
 * damage and how its speed is modified. Implements {@link PathFollower.Mover} so
 * the same A* follower that drives enemies can also drive click-to-move.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class Player implements PathFollower.Mover {
    private Double x;
    private Double y;
    private Double baseSpeed;
    private static final double ARRIVAL_EPS = 0.5;

    // Flipbook animation: one idle frame plus four walk frames, all read once at
    // construction (never during draw). While moving the walk frames cycle at
    // WALK_FPS; standing still shows the idle frame and resets the cycle to
    // walk0. frameTimer accumulates real seconds (dt), so the cadence is
    // time-based rather than a frame count. faceLeft mirrors the sprite for
    // leftward travel.
    private static final int SCALE = 2;
    private static final double WALK_FPS = 10.0;
    private static final String IDLE_PATH = "assets/MainCharacter.png";
    private static final String[] WALK_PATHS = {
        "assets/MainCharacter_walk0.png",
        "assets/MainCharacter_walk1.png",
        "assets/MainCharacter_walk2.png",
        "assets/MainCharacter_walk3.png"
    };
    private BufferedImage idleImage;
    private BufferedImage[] walkFrames;
    private double frameTimer;
    private int walkIndex;
    private boolean faceLeft;
    private boolean moving;

    // The player's collision box. Its size is fixed to the rendered sprite
    // footprint (64x64); only its center moves as the player relocates. It is
    // refreshed from x/y at the end of every movement method via updateHitbox.
    private static final double HITBOX_W = 24.0;
    private static final double HITBOX_H = 30.0;
    private Hitbox hitbox;

    // Current and maximum hit points. The player starts with full health; Game
    // decides when it takes damage (melee contact or a ranged ice-ball hit).
    private int health;
    private final int maxHealth;

    /**
     * Builds a player at (x, y) with full health, default speed, a hitbox
     * centered on its position, and its sprite frames loaded from disk.
     *
     * @param x the starting x-coordinate, in pixels
     * @param y the starting y-coordinate, in pixels
     */
    public Player(Double x, Double y) {
        this.x = x;
        this.y = y;
        this.baseSpeed = 250.0;
        this.hitbox = new Hitbox(x, y, HITBOX_W, HITBOX_H);
        this.maxHealth = 100;
        this.health = maxHealth;
        this.walkFrames = new BufferedImage[WALK_PATHS.length];
        for (int i = 0; i < WALK_PATHS.length; i++) {
            this.walkFrames[i] = loadImage(WALK_PATHS[i]);
        }
        this.idleImage = loadImage(IDLE_PATH);
    }

    // Reads one sprite from disk once, returning null if it cannot be loaded.
    private static BufferedImage loadImage(String path) {
        try {
            return ImageIO.read(new File(path));
        } catch (IOException e) {
            return null;
        }
    }
    
    //Getters
    /**
     * Returns the player's base movement speed.
     *
     * @return the base speed, in pixels per second
     */
    public Double getBaseSpeed() {
        return this.baseSpeed;
    }
    /**
     * Returns the player's current hit points.
     *
     * @return the current health
     */
    public int getHealth() {
        return this.health;
    }
    /**
     * Returns the player's maximum hit points.
     *
     * @return the maximum health
     */
    public int getMaxHealth() {
        return this.maxHealth;
    }
    // True once health has reached 0.
    /**
     * True once health has reached 0.
     *
     * @return true when the player is dead; false otherwise
     */
    public boolean isDead() {
        return this.health <= 0;
    }
    /**
     * Returns the player's current x-coordinate.
     *
     * @return the x position, in pixels
     */
    public double getX() {
        return  this.x;
    }
    /**
     * Returns the player's current y-coordinate.
     *
     * @return the y position, in pixels
     */
    public double getY() {
        return this.y;
    }
    /**
     * Returns the player's collision box.
     *
     * @return the player's hitbox
     */
    public Hitbox getHitbox() {
        return this.hitbox;
    }

    //Setters
    /**
     * Sets the player's base movement speed.
     *
     * @param speed the new base speed, in pixels per second
     */
    public void speedUp(double speed) {
        this.baseSpeed = speed;
    }

    /**
     * Reduces the player's health by {@code amount}, clamped at 0 (health never
     * goes negative). Game calls this when a melee enemy lands a hit (after its
     * brief cooldown) or an enemy ice-ball connects. A non-negative amount is
     * required.
     *
     * @param amount the hit points to subtract; must be non-negative
     * @throws IllegalArgumentException if amount is negative
     */
    public void takeDamage(double amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("damage amount must be >= 0");
        }
        this.health -= amount;
        if (this.health < 0) {
            this.health = 0;
        }
    }

    /**
     * Restores health to its maximum. Game calls this when a level (re)starts so
     * the player begins every level at full HP (including a retry after defeat).
     */
    public void refillHealth() {
        this.health = maxHealth;
    }

    /**
     * Increases the player's health by {@code amount}, clamped at maxHealth (health
     * never goes above maximum). A non-negative amount is required.
     *
     * @param amount the hit points to add; must be non-negative
     * @throws IllegalArgumentException if amount is negative
     */
    public void heal(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("heal amount must be >= 0");
        }
        this.health += amount;
        if (this.health > this.maxHealth) {
            this.health = this.maxHealth;
        }
    }

    //Methods
    /**
     * Moves the player by the given direction deltas at baseSpeed for dt seconds.
     * The caller (Game) is responsible for undoing the move if it enters a wall.
     *
     * @param xChange horizontal direction (-1, 0, or 1)
     * @param yChange vertical direction (-1, 0, or 1)
     * @param dt      the timestep in seconds
     */
    public void movePlayer(int xChange, int yChange, double dt) {
        this.x += xChange * this.baseSpeed * dt;
        this.y += yChange * this.baseSpeed * dt;
        updateHitbox();
    }

    /*
     * Re-centers the collision box on the player's current (x, y). Width and
     * height are unchanged; only the center tracks the sprite. Called at the
     * end of every movement method so the hitbox never lags behind x/y.
     */
    private void updateHitbox() {
        this.hitbox.setCenter(this.x, this.y);
    }

    /**
     * Moves the player in a straight line toward (targetX, targetY) at
     * baseSpeed (px/sec), advancing by at most baseSpeed * dt this tick.
     * There is no path finding: the player heads directly at the point and
     * snaps to it once within ARRIVAL_EPS, then stops. Returns true while a
     * move is still in progress, false once the player has reached (or is
     * already at) the target.
     *
     * @param targetX the destination x-coordinate, in pixels
     * @param targetY the destination y-coordinate, in pixels
     * @param dt      the timestep in seconds
     * @return true while still en route; false once the target is reached
     */
    public boolean moveTowards(double targetX, double targetY, double dt) {
        double dx = targetX - this.x;
        double dy = targetY - this.y;
        double dist = Math.sqrt(dx * dx + dy * dy);
        // Already there (or target equals current position): snap and stop.
        if (dist <= ARRIVAL_EPS) {
            this.x = targetX;
            this.y = targetY;
            updateHitbox();
            return false;
        }
        // Travel the smaller of (step length) and (remaining distance) so we
        // never overshoot the target.
        double step = this.baseSpeed * dt;
        if (step > dist) {
            step = dist;
        }
        this.x += (dx / dist) * step;
        this.y += (dy / dist) * step;
        updateHitbox();
        return true;
    }

    /**
     * Hard-set the player's position and re-center its hitbox. Used by
     * PathFollower's collision rollback to restore a saved position exactly
     * (moveTowards can only step, not teleport).
     *
     * @param x the new x-coordinate, in pixels
     * @param y the new y-coordinate, in pixels
     */
    @Override
    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
        updateHitbox();
    }

    /**
     * Advances the walk/idle flipbook by dt seconds. Game calls this once per
     * tick with the player's NET displacement this tick (dx), which also sets
     * facing: a leftward net move mirrors the sprite, a rightward one clears it,
     * and a purely vertical (or blocked, zero-net) move keeps the last facing.
     * While moving the walk frames cycle at WALK_FPS; standing still shows the
     * idle frame and resets the walk cycle to frame 0.
     *
     * @param dt       the timestep in seconds
     * @param isMoving whether the player relocated this tick
     * @param dx       the net horizontal displacement this tick, for facing
     */
    public void updateAnimation(double dt, boolean isMoving, double dx) {
        if (dx < 0) {
            this.faceLeft = true;
        } else if (dx > 0) {
            this.faceLeft = false;
        }
        this.moving = isMoving;
        if (!isMoving) {
            this.frameTimer = 0.0;
            this.walkIndex = 0;
            return;
        }
        double interval = 1.0 / WALK_FPS;
        this.frameTimer += dt;
        while (this.frameTimer >= interval) {
            this.frameTimer -= interval;
            this.walkIndex = (this.walkIndex + 1) % this.walkFrames.length;
        }
    }

    /**
     * Paints the player (idle frame, or the current walk frame while moving)
     * centered on x/y at the same 2x scale as before, mirrored horizontally when
     * facing left. The caller's Graphics2D is already in world-space and may carry
     * the 50%-alpha composite used to show the player hidden in a bush.
     *
     * @param g2 the world-space graphics context to draw into
     */
    public void draw(Graphics2D g2) {
        BufferedImage img = this.moving ? this.walkFrames[this.walkIndex] : this.idleImage;
        if (img == null) {
            return;
        }
        int w = img.getWidth() * SCALE;
        int h = img.getHeight() * SCALE;
        int left = (int) Math.round(this.x - w / 2.0);
        int top = (int) Math.round(this.y - h / 2.0);
        if (this.faceLeft) {
            AffineTransform saved = g2.getTransform();
            g2.translate(left + w, top);
            g2.scale(-1, 1);
            g2.drawImage(img, 0, 0, w, h, null);
            g2.setTransform(saved);
        } else {
            g2.drawImage(img, left, top, w, h, null);
        }
    }

}
