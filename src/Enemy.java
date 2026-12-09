import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Enemy class
 * Abstract base for hostile entities that chase the player using the SAME A*
 * pathfinding the mouse-controlled player uses (via a shared {@link
 * PathFollower}). Each enemy decides WHERE to chase by overriding {@link
 * #computeTarget}; the follower plans the footprint-aware route around walls
 * and advances the enemy one waypoint at a time with the collision rollback.
 *
 * Two concrete subclasses are provided as nested types:
 *   - {@link Melee}:  paths straight to the player, trying to make contact.
 *   - {@link Ranged}: keeps a standoff band — approaches when too far, retreats
 *                     when too close, holds position in the shooting window.
 *
 * The authoritative list of live enemies lives in {@link Game} (Game owns the
 * simulation), not here. An Enemy just knows how to update and draw itself.
 * Sprites come from the {@code assets/} folder; the draw also outlines the
 * enemy's hitbox in red for debugging.
 *
 * @author  Dang Phan
 * @version December 8, 2026
 */
public abstract class Enemy implements PathFollower.Mover {

    // Draw scale: sprites are painted at 2x the PNG, matching PixelSprite.
    protected static final int SCALE = 2;
    // Snap radius for moveTowards so the follower's "reached" test is stable.
    private static final double ARRIVAL_EPS = 0.5;

    protected double x;
    protected double y;
    protected double baseSpeed;
    protected final Hitbox hitbox;
    protected final String spritePath;

    // ---- Flipbook animation -------------------------------------------------
    // Every frame image is read once at construction (never during draw). While
    // the enemy moves its frames cycle at its own fps; standing still (or frozen
    // because the player is hidden) shows frame 0. faceLeft mirrors the sprite
    // for leftward travel. frameTimer accumulates real seconds (dt).
    protected final BufferedImage[] frames;
    private final double fps;
    private double frameTimer;
    private int frameIndex;
    private boolean faceLeft;
    private boolean moving;

    // ---- Health & combat ----------------------------------------------------
    // Current and maximum hit points. An enemy is removed from the game when
    // health reaches 0 (Game owns that removal). Integers so the HP bar / HUD
    // math stays simple.
    protected int health;
    protected final int maxHealth;
    // Damage this enemy deals when it lands an attack (melee contact or a ranged
    // ice-ball hit). Game reads it via getAttackDamage() when applying damage.
    protected final double attackDamage;
    // Seconds until this enemy may attack again. Ticked down every update() so a
    // melee enemy can't damage the player on every single frame and a ranged
    // enemy fires on its interval. attackReady() reports when it has reached 0.
    protected double attackCooldown;
    // How long attackCooldown is reset to after an attack (subclass configures).
    protected final double attackCooldownDuration;

    // The shared chase brain: plans A* toward whatever goal we hand it.
    private final PathFollower follower = new PathFollower();

    /**
     * Constructs an enemy at the given world-pixel position with the supplied
     * movement speed, hitbox size, flipbook animation frames, health and combat
     * parameters.
     *
     * @param x                      the world-pixel x-coordinate of the enemy center
     * @param y                      the world-pixel y-coordinate of the enemy center
     * @param speed                  the movement speed in pixels per second
     * @param boxW                   the hitbox width in pixels
     * @param boxH                   the hitbox height in pixels
     * @param framePaths             the file paths of the walk-animation frames
     * @param fps                    the animation frame rate while moving
     * @param maxHealth              the enemy's maximum (and starting) hit points
     * @param attackDamage           the damage dealt when an attack lands
     * @param attackCooldownDuration the seconds between successive attacks
     */
    protected Enemy(double x, double y, double speed, double boxW, double boxH,
                    String[] framePaths, double fps, int maxHealth,
                    double attackDamage, double attackCooldownDuration) {
        this.x = x;
        this.y = y;
        this.baseSpeed = speed;
        this.hitbox = new Hitbox(x, y, boxW, boxH);
        this.spritePath = framePaths[0];
        this.fps = fps;
        this.frames = new BufferedImage[framePaths.length];
        for (int i = 0; i < framePaths.length; i++) {
            this.frames[i] = loadImage(framePaths[i]);
        }
        this.maxHealth = maxHealth;
        this.health = maxHealth;
        this.attackDamage = attackDamage;
        this.attackCooldownDuration = attackCooldownDuration;
    }

    // Reads one sprite from disk once, returning null if it cannot be loaded.
    private static BufferedImage loadImage(String path) {
        try {
            return ImageIO.read(new File(path));
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Returns the world-pixel x-coordinate of this enemy's center.
     *
     * @return the x-coordinate
     */
    @Override
    public double getX() {
        return x;
    }

    /**
     * Returns the world-pixel y-coordinate of this enemy's center.
     *
     * @return the y-coordinate
     */
    @Override
    public double getY() {
        return y;
    }

    /**
     * Returns the collision hitbox for this enemy.
     *
     * @return this enemy's {@link Hitbox}
     */
    @Override
    public Hitbox getHitbox() {
        return hitbox;
    }

    /**
     * Returns this enemy's unmodified movement speed.
     *
     * @return the base speed in pixels per second
     */
    public double getBaseSpeed() {
        return baseSpeed;
    }

    /**
     * Returns the file path of this enemy's primary sprite image.
     *
     * @return the sprite path
     */
    public String getSpritePath() {
        return spritePath;
    }

    /**
     * Returns this enemy's current hit points.
     *
     * @return the current health
     */
    public int getHealth() {
        return health;
    }

    /**
     * Returns this enemy's maximum hit points.
     *
     * @return the maximum health
     */
    public int getMaxHealth() {
        return maxHealth;
    }

    /**
     * Returns the damage this enemy deals when an attack lands.
     *
     * @return the attack damage
     */
    public double getAttackDamage() {
        return attackDamage;
    }

    /**
     * Reports whether this enemy has been defeated.
     *
     * @return true once health has reached 0; Game removes dead enemies from its list
     */
    public boolean isDead() {
        return health <= 0;
    }

    /**
     * Reduces this enemy's health by {@code amount}, clamped at 0 (health never
     * goes negative). The caller (Game) decides WHEN damage is dealt — a melee
     * contact, a player arrow, or a ranged ice-ball hit.
     *
     * @param amount the non-negative amount of damage to apply
     * @throws IllegalArgumentException if {@code amount} is negative
     */
    public void takeDamage(double amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("damage amount must be >= 0");
        }
        health -= amount;
        if (health < 0) {
            health = 0;
        }
    }

    /**
     * Reports whether this enemy is off cooldown and may attack again.
     *
     * @return true when the attack cooldown has elapsed
     */
    public boolean attackReady() {
        return attackCooldown <= 0;
    }

    /**
     * Puts this enemy on cooldown for its configured duration (called by Game
     * right after its attack lands).
     */
    public void startAttack() {
        attackCooldown = attackCooldownDuration;
    }

    /**
     * Moves this enemy one step toward (targetX, targetY) at its base speed,
     * advancing by {@code speed * dt} pixels and snapping to the target once
     * within the arrival epsilon.
     *
     * @param targetX the world-pixel x-coordinate to move toward
     * @param targetY the world-pixel y-coordinate to move toward
     * @param dt      the timestep in seconds
     * @return true if the enemy is still some distance from the target, false once reached
     */
    @Override
    public boolean moveTowards(double targetX, double targetY, double dt) {
        double dx = targetX - this.x;
        double dy = targetY - this.y;
        double dist = Math.sqrt(dx * dx + dy * dy);
        if (dist <= ARRIVAL_EPS) {
            setPosition(targetX, targetY);
            return false;
        }
        double step = baseSpeed * dt;
        if (step > dist) {
            step = dist;
        }
        setPosition(this.x + (dx / dist) * step, this.y + (dy / dist) * step);
        return true;
    }

    /**
     * Hard-sets this enemy's position and re-centers its hitbox.
     *
     * @param x the new world-pixel x-coordinate of the enemy center
     * @param y the new world-pixel y-coordinate of the enemy center
     */
    @Override
    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
        hitbox.setCenter(this.x, this.y);
    }

    // ---- Update ----

    /**
     * Advances this enemy one tick.
     *
     * When the player is VISIBLE ({@code hidden == false}) this behaves exactly
     * as before: ask {@link #computeTarget} for the chase goal, refresh the
     * follower's target (without forcing a per-frame re-plan), and step.
     *
     * When the player is HIDDEN (in a bush), the enemy stops where it is: no
     * new target and no movement. Its old route is kept, and Game re-paths it
     * to the player the moment the player leaves the bush.
     *
     * @param map    world for A* and wall collision (null = free movement)
     * @param player the player being chased (used only when not hidden)
     * @param hidden true while the player is concealed (bush): enemy stands still
     * @param dt     timestep in seconds
     */
    public void update(GameMap map, Player player, boolean hidden, double dt) {
        // Tick the attack cooldown even while frozen, so the enemy is ready to
        // strike the instant it can move/attack again.
        if (attackCooldown > 0) {
            attackCooldown -= dt;
        }
        if (hidden) {
            // Frozen: no movement, so the flipbook rests on frame 0.
            moving = false;
            updateAnimation(dt);
            return;
        }
        double startX = this.x;
        double startY = this.y;
        double[] goal = computeTarget(player);
        // Refresh the chase target WITHOUT forcing a per-frame A* re-plan: the
        // follower re-paths on its own cadence. setGoal every tick would snap the
        // first waypoint back to our current tile center and stall the chase.
        follower.setTarget(goal[0], goal[1]);
        follower.update(map, this, dt);
        // Moving only if the follower actually relocated us this tick; a ranged
        // enemy holding in its band moves 0 and so stays on frame 0.
        double dx = this.x - startX;
        double dy = this.y - startY;
        moving = (dx * dx + dy * dy) > 0.01;
        if (dx < 0) {
            faceLeft = true;
        } else if (dx > 0) {
            faceLeft = false;
        }
        updateAnimation(dt);
    }

    // Cycles the flipbook by dt seconds: advances frames while moving at this
    // enemy's fps, and resets to frame 0 (timer included) while standing still.
    private void updateAnimation(double dt) {
        if (!moving) {
            frameTimer = 0.0;
            frameIndex = 0;
            return;
        }
        double interval = 1.0 / fps;
        frameTimer += dt;
        while (frameTimer >= interval) {
            frameTimer -= interval;
            frameIndex = (frameIndex + 1) % frames.length;
        }
    }

    /**
     * Immediately redirects this enemy to a new point (world pixels), bypassing
     * the normal recompute cadence. Used on the hide/unhide transitions so the
     * enemy re-paths the instant the player vanishes (toward last-seen) or
     * reappears (toward the player), rather than waiting up to a full interval.
     *
     * @param x the world-pixel x-coordinate to re-path toward
     * @param y the world-pixel y-coordinate to re-path toward
     */
    public void repathTo(double x, double y) {
        follower.setGoal(x, y);
    }

    /**
     * Subclasses choose the point to path toward (world pixels) given the
     * player's current position.
     *
     * @param player the player being chased, used to compute the chase goal
     * @return a two-element array {x, y} of world-pixel coordinates to path toward
     */
    protected abstract double[] computeTarget(Player player);

    // ---- Drawing ----

    /**
     * Paints the enemy sprite (centered on x/y) and a red hitbox outline. The
     * caller's Graphics2D is expected to already be in world-space transform.
     *
     * @param g2 the graphics context to draw into, already in world-space transform
     */
    public void draw(Graphics2D g2) {
        // Show the current walk frame while moving, otherwise frame 0.
        BufferedImage img = moving ? frames[frameIndex] : frames[0];
        if (img != null) {
            int w = img.getWidth() * SCALE;
            int h = img.getHeight() * SCALE;
            int left = (int) Math.round(x - w / 2.0);
            int top = (int) Math.round(y - h / 2.0);
            if (faceLeft) {
                AffineTransform saved = g2.getTransform();
                g2.translate(left + w, top);
                g2.scale(-1, 1);
                g2.drawImage(img, 0, 0, w, h, null);
                g2.setTransform(saved);
            } else {
                g2.drawImage(img, left, top, w, h, null);
            }
        }
        //drawRedHitbox(g2); debug code
        drawHealthBar(g2);
    }

    /*
     * Paints a small HP bar floating just above this enemy's head (world-space,
     * so it tracks the enemy and scales with the map). A dark backing box shows
     * the full width; a red fill shows the fraction of health remaining. It is
     * always drawn so the player can read every enemy's state at a glance.
     */
    private void drawHealthBar(Graphics2D g2) {
        double barW = Math.max(hitbox.getWidth(), 24.0);
        double barH = 4.0;
        double bx = x - barW / 2.0;
        double by = hitbox.top() - barH - 3.0;
        double frac = (maxHealth > 0) ? (double) health / maxHealth : 0.0;
        if (frac < 0) {
            frac = 0;
        }
        if (frac > 1) {
            frac = 1;
        }
        Color orig = g2.getColor();
        g2.setColor(new Color(0, 0, 0, 200));
        g2.fillRect((int) Math.round(bx), (int) Math.round(by),
                (int) Math.round(barW), (int) Math.round(barH));
        g2.setColor(new Color(220, 40, 40));
        g2.fillRect((int) Math.round(bx), (int) Math.round(by),
                (int) Math.round(barW * frac), (int) Math.round(barH));
        g2.setColor(orig);
    }

    // Outlines this enemy's collision box in red (debug aid the task requests).
    private void drawRedHitbox(Graphics2D g2) {
        Color orig = g2.getColor();
        g2.setColor(Color.RED);
        int hx = (int) Math.round(hitbox.left());
        int hy = (int) Math.round(hitbox.top());
        int hw = (int) Math.round(hitbox.getWidth());
        int hh = (int) Math.round(hitbox.getHeight());
        g2.drawRect(hx, hy, hw, hh);
        g2.setColor(orig);
    }

    // =========================================================================
    //  Melee — closes to the player
    // =========================================================================

    /**
     * Melee enemy: paths directly to the player's position so it tries to reach
     * contact range. Faster but must get all the way to the player.
     */
    public static class Melee extends Enemy {

        private static final String[] SPRITE_FRAMES = {
            "assets/meleeGhostChaser_0.png",
            "assets/meleeGhostChaser_1.png",
            "assets/meleeGhostChaser_2.png"
        };
        // About 5 walk frames per second while chasing.
        private static final double ANIM_FPS = 5.0;
        private static final double HITBOX_W = 24.0;
        private static final double HITBOX_H = 48.0;
        private static final int MAX_HEALTH = 30;
        private static final double ATTACK_DAMAGE = 10.0;
        // "Brief frame" after a melee hit during which it can't damage the player
        // again (contact is continuous, so without this it would drain every tick).
        private static final double ATTACK_COOLDOWN = 0.75;

        /**
         * Constructs a melee enemy at the given world-pixel position and speed.
         *
         * @param x     the world-pixel x-coordinate of the enemy center
         * @param y     the world-pixel y-coordinate of the enemy center
         * @param speed the movement speed in pixels per second
         */
        public Melee(double x, double y, double speed) {
            super(x, y, speed, HITBOX_W, HITBOX_H, SPRITE_FRAMES, ANIM_FPS,
                    MAX_HEALTH, ATTACK_DAMAGE, ATTACK_COOLDOWN);
        }

        /**
         * Targets the player's current position directly, so this enemy closes to
         * contact range.
         *
         * @param player the player being chased
         * @return a two-element array {x, y} of the player's world-pixel coordinates
         */
        @Override
        protected double[] computeTarget(Player player) {
            return new double[] { player.getX(), player.getY() };
        }
    }

    // =========================================================================
    //  Ranged — maintains a standoff band
    // =========================================================================

    /**
     * Ranged enemy: tries to stay between {@code retreatRange} and {@code
     * preferredRange} pixels from the player. When the player is farther than
     * preferredRange it approaches; when closer than retreatRange it backs off
     * by the same distance; otherwise it holds still (in its shooting band).
     */
    public static class Ranged extends Enemy {

        private static final String[] SPRITE_FRAMES = {
            "assets/rangedGhostShooter_0.png",
            "assets/rangedGhostShooter_1.png"
        };
        // About 4 walk frames per second while repositioning.
        private static final double ANIM_FPS = 4.0;
        private static final double HITBOX_W = 24.0;
        private static final double HITBOX_H = 30.0;
        private static final int MAX_HEALTH = 20;
        private static final double ATTACK_DAMAGE = 6.0;
        // Fires one ice-ball every 3 s while the player is within SHOOT_RANGE.
        private static final double ATTACK_COOLDOWN = 3.0;
        // Distance (player-center -> enemy-center) within which the ranged enemy
        // shoots. The task fixes this at 500.
        public static final double SHOOT_RANGE = 500.0;
        // Ice-ball flight speed (px/sec), tuned slower than the player's arrow.
        public static final double ICE_BALL_SPEED = 420.0;

        private final double preferredRange;
        private final double retreatRange;

        /**
         * Constructs a ranged enemy at the given world-pixel position and speed,
         * using the default standoff ranges (preferred 180, retreat 100).
         *
         * @param x     the world-pixel x-coordinate of the enemy center
         * @param y     the world-pixel y-coordinate of the enemy center
         * @param speed the movement speed in pixels per second
         */
        public Ranged(double x, double y, double speed) {
            this(x, y, speed, 180.0, 100.0);
        }

        /**
         * Constructs a ranged enemy with explicit standoff ranges.
         *
         * @param x              the world-pixel x-coordinate of the enemy center
         * @param y              the world-pixel y-coordinate of the enemy center
         * @param speed          the movement speed in pixels per second
         * @param preferredRange the distance it tries to approach to
         * @param retreatRange   the distance it backs off to when closer than this
         */
        public Ranged(double x, double y, double speed,
                      double preferredRange, double retreatRange) {
            super(x, y, speed, HITBOX_W, HITBOX_H, SPRITE_FRAMES, ANIM_FPS,
                    MAX_HEALTH, ATTACK_DAMAGE, ATTACK_COOLDOWN);
            this.preferredRange = preferredRange;
            this.retreatRange = retreatRange;
        }

        /**
         * Returns the distance from the player within which this enemy shoots ice-balls.
         *
         * @return the shoot range in pixels
         */
        public double getShootRange() {
            return SHOOT_RANGE;
        }

        /**
         * Chooses the standoff point to path toward: approaches when too far,
         * retreats when too close, and holds position within the shooting band.
         *
         * @param player the player being tracked
         * @return a two-element array {x, y} of world-pixel coordinates to path toward
         */
        @Override
        protected double[] computeTarget(Player player) {
            double dx = player.getX() - this.x;
            double dy = player.getY() - this.y;
            double dist = Math.sqrt(dx * dx + dy * dy);

            if (dist < retreatRange) {
                // Too close: move away along the player->self direction.
                double nx = (dist > 0) ? dx / dist : 1.0;
                double ny = (dist > 0) ? dy / dist : 0.0;
                return new double[] { this.x - nx * preferredRange,
                        this.y - ny * preferredRange };
            } else if (dist > preferredRange) {
                // Too far: close in on the player.
                return new double[] { player.getX(), player.getY() };
            }
            // In band: hold position.
            return new double[] { this.x, this.y };
        }
    }
}
