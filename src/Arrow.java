/**
 * Arrow class
 * A single homing projectile (League-of-Legends-style auto-attack). It is fired
 * at one Enemy and, on every tick, turns to face that target's CURRENT center
 * before moving straight at it, so it curves to keep following the enemy until
 * contact. Because its speed (set when fired) exceeds every enemy's, it always
 * eventually catches its target.
 *
 * The arrow carries its hit damage, but the game layer (see Game) is the one
 * that actually applies it to the target's health and removes this arrow on a
 * hit. The arrow only knows how to advance itself and report whether its tip
 * hitbox currently overlaps its target. If the target disappears, the arrow is
 * considered dead too (the caller checks getTarget against the live enemy list).
 *
 * Geometry note: the arrow's (x, y) IS its tip. Its collision box is a small
 * 8x8 square centered on that tip, so the arrow registers a hit when the very
 * front of the sprite touches the enemy.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class Arrow {
    // The tip hitbox is a small square centered on the arrow's position.
    private static final double HITBOX_SIZE = 8.0;
    // Default damage dealt on a hit when the caller doesn't specify one.
    public static final double DEFAULT_DAMAGE = 10.0;

    private double x;
    private double y;
    private final double speed;
    // The enemy this arrow is locked onto for its whole flight.
    private final Enemy target;
    // Health the target loses when this arrow's tip overlaps it (applied by Game).
    private final double damage;
    // 8x8 collision box, kept centered on the tip (x, y) after every move.
    private final Hitbox hitbox;

    /**
     * Builds an arrow at (x, y) with {@link #DEFAULT_DAMAGE}, locked onto the
     * given target.
     *
     * @param x      the starting x-coordinate (the arrow's tip), in pixels
     * @param y      the starting y-coordinate (the arrow's tip), in pixels
     * @param speed  the flight speed, in pixels per second
     * @param target the enemy this arrow homes onto for its whole flight
     */
    public Arrow(double x, double y, double speed, Enemy target) {
        this(x, y, speed, target, DEFAULT_DAMAGE);
    }

    /**
     * Builds an arrow at (x, y) with an explicit hit damage, locked onto the
     * given target.
     *
     * @param x      the starting x-coordinate (the arrow's tip), in pixels
     * @param y      the starting y-coordinate (the arrow's tip), in pixels
     * @param speed  the flight speed, in pixels per second
     * @param target the enemy this arrow homes onto for its whole flight
     * @param damage the damage the target loses on a hit
     */
    public Arrow(double x, double y, double speed, Enemy target, double damage) {
        this.x = x;
        this.y = y;
        this.speed = speed;
        this.target = target;
        this.damage = damage;
        this.hitbox = new Hitbox(x, y, HITBOX_SIZE, HITBOX_SIZE);
    }

    // ---- Getters (used by the panel for drawing/rotation and by Game) ----
    /**
     * Returns the current x-coordinate of the arrow's tip.
     *
     * @return the tip x position, in pixels
     */
    public double getX() {
        return x;
    }

    /**
     * Returns the current y-coordinate of the arrow's tip.
     *
     * @return the tip y position, in pixels
     */
    public double getY() {
        return y;
    }

    /**
     * Returns the arrow's flight speed.
     *
     * @return the speed, in pixels per second
     */
    public double getSpeed() {
        return speed;
    }

    /**
     * Returns the enemy this arrow is locked onto.
     *
     * @return the target enemy
     */
    public Enemy getTarget() {
        return target;
    }

    /**
     * Returns the damage this arrow deals on a hit.
     *
     * @return the hit damage
     */
    public double getDamage() {
        return damage;
    }

    /**
     * Returns the arrow's tip hitbox.
     *
     * @return the 8x8 collision box centered on the tip
     */
    public Hitbox getHitbox() {
        return hitbox;
    }

    /**
     * Advances the arrow one tick: re-aim at wherever the target is NOW, then
     * travel up to (speed * dt) toward it. Turning before moving every tick is
     * what makes the flight home in on a dodging enemy. The step is capped at
     * the remaining distance so a very fast frame never overshoots the center.
     * The hitbox is re-centered on the new tip position.
     *
     * @param dt the timestep in seconds
     */
    public void update(double dt) {
        double dx = target.getX() - x;
        double dy = target.getY() - y;
        double dist = Math.sqrt(dx * dx + dy * dy);
        if (dist > 0) {
            double step = speed * dt;
            if (step > dist) {
                step = dist;
            }
            x += (dx / dist) * step;
            y += (dy / dist) * step;
            hitbox.setCenter(x, y);
        }
    }

    /**
     * True when the arrow's tip box overlaps its target's hitbox this tick.
     * The game turns this into the actual hit event (and arrow removal).
     *
     * @return true when the arrow's tip currently overlaps its target
     */
    public boolean hasHit() {
        return hitbox.overlaps(target.getHitbox());
    }
}
