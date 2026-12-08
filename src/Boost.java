/**
 * A collectible power-up ("boost") that sits on the map until picked up or
 * used. Each boost has a type, a world-pixel position, a hitbox for collision,
 * and a countdown timer after which it expires.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class Boost {
    /**
     * The kind of effect a boost produces when used.
     */
    public enum Type {
        HEAL, GHOST, RAGE, DASH, FLASH
    }

    private static final double HITBOX_SIZE = 24.0;

    private final Type type;
    private double x;
    private double y;
    private final Hitbox hitbox;
    // Seconds remaining before this ground boost expires. Ticked down by Game.update.
    private double timeRemaining;

    /**
     * Constructs a boost of the given type at the world-pixel position (x, y),
     * with the supplied lifetime before it expires.
     *
     * @param type     the kind of effect this boost produces when used
     * @param x        the world-pixel x-coordinate of the boost center
     * @param y        the world-pixel y-coordinate of the boost center
     * @param lifetime the number of seconds the boost remains on the map
     */
    public Boost(Type type, double x, double y, double lifetime) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.hitbox = new Hitbox(x, y, HITBOX_SIZE, HITBOX_SIZE);
        this.timeRemaining = lifetime;
    }

    /**
     * Returns the type of effect this boost produces.
     *
     * @return this boost's {@link Type}
     */
    public Type getType() {
        return this.type;
    }

    /**
     * Returns the world-pixel x-coordinate of this boost's center.
     *
     * @return the x-coordinate
     */
    public double getX() {
        return this.x;
    }

    /**
     * Returns the world-pixel y-coordinate of this boost's center.
     *
     * @return the y-coordinate
     */
    public double getY() {
        return this.y;
    }

    /**
     * Returns the collision hitbox for this boost.
     *
     * @return this boost's {@link Hitbox}
     */
    public Hitbox getHitbox() {
        return this.hitbox;
    }

    /**
     * Hard-sets the boost's position and re-centers its hitbox. A placed boost
     * never moves on its own; this exists for spawn placement (build at the
     * origin, then move to the chosen tile center).
     *
     * @param x the new world-pixel x-coordinate of the boost center
     * @param y the new world-pixel y-coordinate of the boost center
     */
    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
        this.hitbox.setCenter(x, y);
    }

    /**
     * Returns the number of seconds remaining before this boost expires.
     *
     * @return the remaining lifetime in seconds
     */
    public double getTimeRemaining() {
        return this.timeRemaining;
    }

    /**
     * Advances the expiry countdown by dt seconds.
     *
     * @param dt the elapsed time, in seconds, to subtract from the countdown
     * @return true when the boost has expired (timeRemaining <= 0) and should
     *         be removed from the world
     */
    public boolean tick(double dt) {
        this.timeRemaining -= dt;
        return this.timeRemaining <= 0;
    }

    /**
     * Applies this boost's effect to the player. cursorX/cursorY are the map-pixel
     * position of the mouse cursor at the time of use, passed for future boosts
     * that need aiming (Heal ignores them). Only HEAL acts here: the other boosts
     * change nothing through apply — Ghost/Rage (re)start their effect timers in
     * Game.useBoost, Dash begins its movement there (advanced by Game.update), and
     * Flash teleports the player instantly in Game.useBoost.
     *
     * @param player  the player the effect is applied to
     * @param cursorX the world-pixel x-coordinate of the mouse cursor at use time
     * @param cursorY the world-pixel y-coordinate of the mouse cursor at use time
     */
    public void apply(Player player, double cursorX, double cursorY) {
        if (type == Type.HEAL) {
            int healAmount = (int) (player.getMaxHealth() * 0.10);
            player.heal(healAmount);
        }
    }
}
