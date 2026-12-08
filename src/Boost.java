public class Boost {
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

    public Boost(Type type, double x, double y, double lifetime) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.hitbox = new Hitbox(x, y, HITBOX_SIZE, HITBOX_SIZE);
        this.timeRemaining = lifetime;
    }

    public Type getType() {
        return this.type;
    }

    public double getX() {
        return this.x;
    }

    public double getY() {
        return this.y;
    }

    public Hitbox getHitbox() {
        return this.hitbox;
    }

    /*
     * Hard-set the boost's position and re-center its hitbox. A placed boost
     * never moves on its own; this exists for spawn placement (build at the
     * origin, then move to the chosen tile center).
     */
    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
        this.hitbox.setCenter(x, y);
    }

    public double getTimeRemaining() {
        return this.timeRemaining;
    }

    // Advances the expiry countdown by dt seconds. Returns true when the boost
    // has expired (timeRemaining <= 0) and should be removed from the world.
    public boolean tick(double dt) {
        this.timeRemaining -= dt;
        return this.timeRemaining <= 0;
    }

    /*
     * Applies this boost's effect to the player. cursorX/cursorY are the map-pixel
     * position of the mouse cursor at the time of use, passed for future boosts
     * that need aiming (Heal ignores them). Only HEAL acts here: the other boosts
     * change nothing through apply — Ghost/Rage (re)start their effect timers in
     * Game.useBoost, Dash begins its movement there (advanced by Game.update), and
     * Flash teleports the player instantly in Game.useBoost.
     */
    public void apply(Player player, double cursorX, double cursorY) {
        if (type == Type.HEAL) {
            int healAmount = (int) (player.getMaxHealth() * 0.10);
            player.heal(healAmount);
        }
    }
}
