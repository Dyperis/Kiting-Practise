import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * PathFollower class
 * Shared A* waypoint-following used by BOTH the mouse-controlled player and the
 * chasing enemies. Given a goal point it asks {@link Pathfinder} for a
 * footprint-aware route around solid tiles, then advances the mover toward the
 * route one waypoint at a time on a fixed recompute cadence (so A* isn't run
 * every single frame for every entity).
 *
 * It also owns the collision rule the codebase uses everywhere: before moving
 * it SAVES the mover's position, MOVES it toward the waypoint, and RESTORES the
 * saved position if the new spot overlaps a solid tile. That is why any actor
 * that follows a path (player or enemy) is driven through this one class rather
 * than duplicating the save/move/restore dance.
 *
 * The follower itself holds no game state about what the goal means; callers
 * (Game for the player and each Enemy) decide the goal and feed it in via
 * {@link #setGoal}.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class PathFollower {

    /**
     * Minimal contract for anything this follower can drive: a positioned box
     * that can step toward a point and be teleported back when a move is
     * rejected. Both {@link Player} and {@link Enemy} implement it.
     */
    public interface Mover {
        /**
         * Returns the mover's current world-pixel x-coordinate.
         *
         * @return the x-coordinate
         */
        double getX();

        /**
         * Returns the mover's current world-pixel y-coordinate.
         *
         * @return the y-coordinate
         */
        double getY();

        /**
         * Returns the mover's collision hitbox.
         *
         * @return the {@link Hitbox}
         */
        Hitbox getHitbox();

        /**
         * Moves at most (speed * dt) toward (targetX, targetY).
         *
         * @param targetX the world-pixel x-coordinate to move toward
         * @param targetY the world-pixel y-coordinate to move toward
         * @param dt      the timestep in seconds
         * @return true while still en route, false once the point is reached (snapped to)
         */
        boolean moveTowards(double targetX, double targetY, double dt);

        /**
         * Hard-sets the position (and its hitbox) for the collision rollback.
         *
         * @param x the new world-pixel x-coordinate
         * @param y the new world-pixel y-coordinate
         */
        void setPosition(double x, double y);
    }

    // Distance under which a leading waypoint is treated as "already at/behind
    // the mover" and skipped on recompute. Half a 32px tile is 16; a little
    // slack catches the mover's own tile anchor even when it sits off-center.
    private static final double BACKWARD_PRUNE = 20.0;

    // Arrival radius: matches the movers' own snap threshold in moveTowards, so a
    // slide that reaches the waypoint is recognized as "arrived".
    private static final double ARRIVE_EPS = 0.6;

    // Seconds between A* recomputes (counted with the dt passed to update, so it
    // no longer depends on the frame rate). Each re-plan restarts the route from
    // the mover's own tile, so re-planning too often makes slow movers (in a
    // river) keep turning back toward that tile and jitter in place.
    private static final double RECOMPUTE_INTERVAL = 0.4;

    private double goalX;
    private double goalY;
    private boolean hasGoal = false;
    // Frames until the next recompute; forced on setGoal so a new goal is used
    // immediately rather than after a cooldown.
    private double cooldown = 0.0;

    // The remaining waypoints to follow (index 0 is the next one to head for).
    private final List<Point2D.Double> waypoints = new ArrayList<>();
    private int index = 0;

    /**
     * Records a brand-new destination and forces a re-plan on the very next
     * update. Used for one-shot goals (a player click) where following the old
     * path for a few frames would feel laggy.
     *
     * @param x the world-pixel x-coordinate of the new goal
     * @param y the world-pixel y-coordinate of the new goal
     */
    public void setGoal(double x, double y) {
        this.goalX = x;
        this.goalY = y;
        this.hasGoal = true;
        this.cooldown = 0.0;
    }

    /**
     * Refreshes the destination for a CONTINUOUS chaser (an enemy tracking a
     * moving player) WITHOUT resetting the cooldown. The goal coordinates are
     * updated so the next scheduled recompute aims at the new spot, but the
     * existing waypoint path is kept until that cadence fires. This is what
     * prevents a per-frame re-plan from snapping the actor back onto its current
     * tile center and stalling.
     *
     * @param x the world-pixel x-coordinate of the updated target
     * @param y the world-pixel y-coordinate of the updated target
     */
    public void setTarget(double x, double y) {
        this.goalX = x;
        this.goalY = y;
        this.hasGoal = true;
    }

    /**
     * Reports whether a destination has been set.
     *
     * @return true if this follower currently has a goal
     */
    public boolean hasGoal() {
        return hasGoal;
    }

    /**
     * Returns the world-pixel x-coordinate of the current goal.
     *
     * @return the goal's x-coordinate
     */
    public double getGoalX() {
        return goalX;
    }

    /**
     * Returns the world-pixel y-coordinate of the current goal.
     *
     * @return the goal's y-coordinate
     */
    public double getGoalY() {
        return goalY;
    }

    /**
     * Runs one follower tick for {@code mover}: (re)plan if due, then advance
     * toward the current waypoint using the save/move/restore collision rule.
     * A null {@code map} means there is nothing to path around, so the mover
     * heads in a straight line to the goal.
     *
     * @param map   the world for A* and wall collision, or null for free movement
     * @param mover the entity being driven along the path
     * @param dt    the timestep in seconds
     */
    public void update(GameMap map, Mover mover, double dt) {
        if (!hasGoal) {
            return;
        }
        if (cooldown <= 0) {
            recomputePath(map, mover);
            cooldown = RECOMPUTE_INTERVAL;
        } else {
            cooldown -= dt;
        }
        step(mover, map, dt);
    }

    /*
     * Plans an A* route (footprint-aware) from the mover's current position to
     * the goal and stores the waypoints to follow. findPath returns the mover's
     * current center at index 0, so we keep entries 1..n. With no map there is
     * nothing to search: fall back to a single straight-line waypoint.
     */
    private void recomputePath(GameMap map, Mover mover) {
        waypoints.clear();
        index = 0;
        if (map == null) {
            waypoints.add(new Point2D.Double(goalX, goalY));
            return;
        }
        List<Point2D.Double> found =
                Pathfinder.findPath(map, mover.getHitbox(), goalX, goalY);
        for (int i = 1; i < found.size(); i++) {
            waypoints.add(found.get(i));
        }
        if (waypoints.isEmpty()) {
            // Unreachable (or already on the goal): head straight at the goal so
            // the chase still closes, rather than holding on a phantom path.
            waypoints.add(new Point2D.Double(goalX, goalY));
        }
        pruneLeadingWaypoints(mover.getX(), mover.getY());
    }

    /*
     * A freshly planned route starts at the mover's own aligned tile anchor,
     * which can sit a few pixels BEHIND it (the mover is off-center within that
     * tile). Following it pulls the mover backward; combined with the periodic
     * recompute this made the actor oscillate in place (and stall on water, where
     * it kept snapping back to the current river tile instead of crossing). Skip
     * such leading waypoints so the mover always commits to a point genuinely
     * ahead. A waypoint is skipped if it is very close, OR if it is behind the
     * mover: the direction to it points away from the waypoint after it
     * (negative dot product). The distance test alone missed diagonal moves,
     * where the own-tile anchor can be up to 16 * sqrt(2) = 22.6 px away.
     * The final waypoint (the goal) is never pruned.
     */
    private void pruneLeadingWaypoints(double cx, double cy) {
        while (waypoints.size() > 1 && index < waypoints.size() - 1) {
            Point2D.Double w = waypoints.get(index);
            Point2D.Double next = waypoints.get(index + 1);
            double toWx = w.x - cx;
            double toWy = w.y - cy;
            double toNextX = next.x - cx;
            double toNextY = next.y - cy;
            boolean close = Math.hypot(toWx, toWy) <= BACKWARD_PRUNE;
            boolean behind = toWx * toNextX + toWy * toNextY < 0;
            if (close || behind) {
                index++;
            } else {
                break;
            }
        }
    }

    /*
     * Advances toward the current waypoint using save -> move -> restore, but
     * with axis-separated SLIDING so the mover never freezes on a corner.
     *
     * The tile-based A* reserves only whole-tile footprints, yet an entity's
     * pixel hitbox can overlap a neighbouring wall tile when it sits off the
     * tile centre. A naive "step then undo the whole step on collision" would
     * then loop forever (move, collide, restore, repeat) and the actor would
     * stall — which is exactly what happened on wall corners and at river edges.
     * So if the combined step collides we restore and retry each axis on its
     * own, letting the actor slide along the wall; and if BOTH axes are blocked
     * (truly boxed in) we give up on this waypoint and let the next recompute
     * reroute, instead of grinding in place.
     */
    private void step(Mover mover, GameMap map, double dt) {
        if (index >= waypoints.size()) {
            hasGoal = false;
            return;
        }
        Point2D.Double wp = waypoints.get(index);
        double savedX = mover.getX();
        double savedY = mover.getY();

        // 1) Try the full step toward the waypoint.
        boolean enRoute = mover.moveTowards(wp.x, wp.y, dt);
        if (map == null || !map.collidesWithSolid(mover.getHitbox())) {
            if (!enRoute) {
                advanceOrFinish();
            }
            return;
        }

        // 2) Full step hit a wall: restore, then SLIDE on each axis in turn so
        //    the mover can follow walls instead of grinding to a halt.
        mover.setPosition(savedX, savedY);
        boolean movedX = slideAxis(mover, map, wp.x, wp.y, dt, true);
        boolean movedY = slideAxis(mover, map, wp.x, wp.y, dt, false);

        // Arrived (snapped) or fully boxed? Either way move on so we re-route
        // next tick instead of stalling. "Arrived" is re-measured because the
        // per-axis slides (not the reverted full step) set the real position.
        boolean arrived = Math.hypot(mover.getX() - wp.x, mover.getY() - wp.y) <= ARRIVE_EPS;
        if (arrived || (!movedX && !movedY)) {
            advanceOrFinish();
        }
    }

    /*
     * Single-axis slide toward the waypoint: advance on just the X (or Y) axis
     * from the mover's CURRENT position, undoing it if that alone collides. The
     * second axis stays wherever the first slide left it, so the two calls
     * together trace along a wall. Returns true if the axis move stuck.
     */
    private boolean slideAxis(Mover mover, GameMap map,
                              double wpX, double wpY, double dt, boolean xAxis) {
        double cx = mover.getX();
        double cy = mover.getY();
        double ax = xAxis ? wpX : cx;
        double ay = xAxis ? cy : wpY;
        mover.moveTowards(ax, ay, dt);
        if (map.collidesWithSolid(mover.getHitbox())) {
            // Revert only this axis, keeping the other slide's progress.
            mover.setPosition(xAxis ? cx : mover.getX(),
                              xAxis ? mover.getY() : cy);
            return false;
        }
        return true;
    }

    // Moves to the next waypoint, or clears the goal when the route is done.
    private void advanceOrFinish() {
        index++;
        if (index >= waypoints.size()) {
            hasGoal = false;
        }
    }
}
