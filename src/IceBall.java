import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * IceBall class
 * A projectile thrown by a ranged enemy at the player (the enemy-side mirror of
 * {@link Arrow}). Unlike the homing arrow, an ice-ball plans its route ONCE, at
 * the moment it is thrown, using {@link Pathfinder}'s footprint-aware A* (the
 * very same pathfinding the player and enemies use) toward the player's CURRENT
 * position. After launch it simply follows that fixed list of waypoints; the
 * path is NEVER recomputed, so a player who dodges (or breaks line of sight)
 * after the throw makes the ball continue to where the player WAS and miss.
 *
 * The ball carries its hit damage, but the game layer (see Game) is the one
 * that actually applies it to the player's health and removes the ball on a
 * hit or once the route is finished/expired.
 *
 * Geometry note: the ball's (x, y) IS its center, and its collision box is a
 * small 10x10 square centered there. Pathfinder is given that box as the
 * "actor" so the route it returns clears solid tiles for a box this size.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class IceBall {
    // The collision box is a small square centered on the ball's position.
    private static final double HITBOX_SIZE = 10.0;
    // Snap radius: a waypoint this close counts as reached and we advance.
    private static final double ARRIVE_EPS = 1.0;
    // Seconds a ball may live before it expires (route finished mid-flight or a
    // very long detour). Bounds worst-case lifetime; the caller prunes on this.
    private static final double MAX_LIFE = 5.0;

    private double x;
    private double y;
    private final double speed;
    // The player this ball is aimed at, kept ONLY for hit detection: the ball
    // tests its box against the player's CURRENT hitbox, but it never re-aims.
    private final Player target;
    // Health the player loses when this ball connects (applied by Game).
    private final double damage;
    // 10x10 collision box, kept centered on (x, y) after every move.
    private final Hitbox hitbox;
    // Seconds this ball has been alive; expired at MAX_LIFE.
    private double age;

    // The fixed route: world-pixel waypoints computed once at construction.
    // index is the next waypoint to head toward; when it runs off the end the
    // ball has finished its throw (reached the goal tile / missed).
    private final List<Point2D.Double> waypoints = new ArrayList<>();
    private int index = 0;
    // True once the ball has walked off the end of its (fixed) route.
    private boolean finished = false;

    /**
     * Builds a ball at (x, y) aimed at {@code target}'s position AT THIS
     * INSTANT. When {@code map} is non-null the route is planned with A*
     * (Pathfinder.findPath) around solid tiles and frozen; with no map the ball
     * simply flies in a straight line to the goal point.
     *
     * @param x      the starting x-coordinate (the ball's center), in pixels
     * @param y      the starting y-coordinate (the ball's center), in pixels
     * @param speed  the flight speed, in pixels per second
     * @param target the player this ball is aimed at (used only for hit tests)
     * @param damage the damage the player loses when this ball connects
     * @param map    the world to path around, or null for a straight-line throw
     */
    public IceBall(double x, double y, double speed, Player target,
                   double damage, GameMap map) {
        this.x = x;
        this.y = y;
        this.speed = speed;
        this.target = target;
        this.damage = damage;
        this.hitbox = new Hitbox(x, y, HITBOX_SIZE, HITBOX_SIZE);
        this.age = 0;
        planRouteOnce(map, target.getX(), target.getY());
    }

    /*
     * Runs A* exactly once and stores the resulting waypoints. findPath returns
     * the ball's current center at index 0, so we keep entries 1..n (the route
     * plus the final goal point). If the goal is unreachable / already occupied
     * (or there is no map to plan against), fall back to a single straight-line
     * waypoint at the goal so the ball still flies somewhere.
     */
    private void planRouteOnce(GameMap map, double goalX, double goalY) {
        if (map != null) {
            List<Point2D.Double> found =
                    Pathfinder.findPath(map, hitbox, goalX, goalY);
            for (int i = 1; i < found.size(); i++) {
                waypoints.add(found.get(i));
            }
        }
        if (waypoints.isEmpty()) {
            waypoints.add(new Point2D.Double(goalX, goalY));
        }
    }

    // ---- Getters (used by the panel for drawing and by Game) ----
    /**
     * Returns the current x-coordinate of the ball's center.
     *
     * @return the x position, in pixels
     */
    public double getX() {
        return x;
    }

    /**
     * Returns the current y-coordinate of the ball's center.
     *
     * @return the y position, in pixels
     */
    public double getY() {
        return y;
    }

    /**
     * Returns the ball's flight speed.
     *
     * @return the speed, in pixels per second
     */
    public double getSpeed() {
        return speed;
    }

    /**
     * Returns the player this ball is aimed at (for hit detection only).
     *
     * @return the target player
     */
    public Player getTarget() {
        return target;
    }

    /**
     * Returns the damage this ball deals on a hit.
     *
     * @return the hit damage
     */
    public double getDamage() {
        return damage;
    }

    /**
     * Returns the ball's collision box.
     *
     * @return the 10x10 hitbox centered on the ball's position
     */
    public Hitbox getHitbox() {
        return hitbox;
    }

    /**
     * Advances the ball one tick along its FROZEN route. It never re-paths: it
     * just steps up to (speed * dt) toward the current waypoint, and when it
     * arrives, advances to the next. Walking off the end sets {@code finished}.
     * The hitbox is re-centered on the new position and the age is advanced.
     *
     * @param dt the timestep in seconds
     */
    public void update(double dt) {
        age += dt;
        if (finished) {
            return;
        }
        Point2D.Double wp = waypoints.get(index);
        double dx = wp.x - x;
        double dy = wp.y - y;
        double dist = Math.sqrt(dx * dx + dy * dy);
        if (dist <= ARRIVE_EPS) {
            // At (or past) this waypoint: snap and move to the next, or finish.
            x = wp.x;
            y = wp.y;
            hitbox.setCenter(x, y);
            index++;
            if (index >= waypoints.size()) {
                finished = true;
            }
            return;
        }
        double step = speed * dt;
        if (step > dist) {
            step = dist;
        }
        x += (dx / dist) * step;
        y += (dy / dist) * step;
        hitbox.setCenter(x, y);
    }

    /**
     * True when the ball's box overlaps the player's CURRENT hitbox this tick.
     * The game turns this into the actual hit event (damage + ball removal).
     *
     * @return true when the ball currently overlaps the player's hitbox
     */
    public boolean hasHit() {
        return hitbox.overlaps(target.getHitbox());
    }

    /**
     * True when this ball should be retired without dealing damage: either the
     * player has died, the ball outlived MAX_LIFE, or its frozen route is fully
     * walked and it still hasn't connected (a clean miss).
     *
     * @return true when this ball should be removed without applying damage
     */
    public boolean shouldExpire() {
        return finished || age >= MAX_LIFE;
    }
}
