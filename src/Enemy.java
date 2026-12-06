import java.awt.*;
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
 * @author Purdue CS
 * @version December 6, 2026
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

    // The shared chase brain: plans A* toward whatever goal we hand it.
    private final PathFollower follower = new PathFollower();

    // Lazily-loaded sprite image (loaded once, then reused each frame).
    private BufferedImage image;
    private boolean imageLoaded = false;

    protected Enemy(double x, double y, double speed, double boxW, double boxH,
                    String spritePath) {
        this.x = x;
        this.y = y;
        this.baseSpeed = speed;
        this.hitbox = new Hitbox(x, y, boxW, boxH);
        this.spritePath = spritePath;
    }

    // ---- Getters ----
    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    @Override
    public Hitbox getHitbox() {
        return hitbox;
    }

    public double getBaseSpeed() {
        return baseSpeed;
    }

    public String getSpritePath() {
        return spritePath;
    }

    // ---- PathFollower.Mover ----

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
        if (hidden) {
            return;
        }
        double[] goal = computeTarget(player);
        // Refresh the chase target WITHOUT forcing a per-frame A* re-plan: the
        // follower re-paths on its own cadence. setGoal every tick would snap the
        // first waypoint back to our current tile center and stall the chase.
        follower.setTarget(goal[0], goal[1]);
        follower.update(map, this, dt);
    }

    /**
     * Immediately redirects this enemy to a new point (world pixels), bypassing
     * the normal recompute cadence. Used on the hide/unhide transitions so the
     * enemy re-paths the instant the player vanishes (toward last-seen) or
     * reappears (toward the player), rather than waiting up to a full interval.
     */
    public void repathTo(double x, double y) {
        follower.setGoal(x, y);
    }

    /**
     * Subclasses choose the point to path toward (world pixels) given the
     * player's current position. Returned as {x, y}.
     */
    protected abstract double[] computeTarget(Player player);

    // ---- Drawing ----

    /**
     * Paints the enemy sprite (centered on x/y) and a red hitbox outline. The
     * caller's Graphics2D is expected to already be in world-space transform.
     */
    public void draw(Graphics2D g2) {
        BufferedImage img = ensureImage();
        if (img != null) {
            int w = img.getWidth() * SCALE;
            int h = img.getHeight() * SCALE;
            int left = (int) Math.round(x - w / 2.0);
            int top = (int) Math.round(y - h / 2.0);
            g2.drawImage(img, left, top, w, h, null);
        }
        drawRedHitbox(g2);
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

    // Loads the sprite from disk the first time it's needed (tolerates misses).
    private BufferedImage ensureImage() {
        if (!imageLoaded) {
            imageLoaded = true;
            try {
                image = ImageIO.read(new File(spritePath));
            } catch (IOException e) {
                image = null;
            }
        }
        return image;
    }

    // =========================================================================
    //  Melee — closes to the player
    // =========================================================================

    /**
     * Melee enemy: paths directly to the player's position so it tries to reach
     * contact range. Faster but must get all the way to the player.
     */
    public static class Melee extends Enemy {

        private static final String SPRITE = "assets/meleeGhostChaser.png";
        private static final double HITBOX_W = 24.0;
        private static final double HITBOX_H = 48.0;

        public Melee(double x, double y, double speed) {
            super(x, y, speed, HITBOX_W, HITBOX_H, SPRITE);
        }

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

        private static final String SPRITE = "assets/rangedGhostShooter.png";
        private static final double HITBOX_W = 24.0;
        private static final double HITBOX_H = 30.0;

        private final double preferredRange;
        private final double retreatRange;

        public Ranged(double x, double y, double speed) {
            this(x, y, speed, 180.0, 100.0);
        }

        public Ranged(double x, double y, double speed,
                      double preferredRange, double retreatRange) {
            super(x, y, speed, HITBOX_W, HITBOX_H, SPRITE);
            this.preferredRange = preferredRange;
            this.retreatRange = retreatRange;
        }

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
