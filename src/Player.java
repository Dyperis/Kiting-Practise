public class Player implements PathFollower.Mover {
    private Double x;
    private Double y;
    private Double baseSpeed;
    private static final double ARRIVAL_EPS = 0.5;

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

    public Player(Double x, Double y) {
        this.x = x;
        this.y = y;
        this.baseSpeed = 250.0;
        this.hitbox = new Hitbox(x, y, HITBOX_W, HITBOX_H);
        this.maxHealth = 100;
        this.health = maxHealth;
    }
    
    //Getters
    public Double getBaseSpeed() {
        return this.baseSpeed;
    }
    public int getHealth() {
        return this.health;
    }
    public int getMaxHealth() {
        return this.maxHealth;
    }
    // True once health has reached 0.
    public boolean isDead() {
        return this.health <= 0;
    }
    public double getX() {
        return  this.x;
    }
    public double getY() {
        return this.y;
    }
    public Hitbox getHitbox() {
        return this.hitbox;
    }

    //Setters
    public void speedUp(double speed) {
        this.baseSpeed = speed;
    }

    /*
     * Reduces the player's health by {@code amount}, clamped at 0 (health never
     * goes negative). Game calls this when a melee enemy lands a hit (after its
     * brief cooldown) or an enemy ice-ball connects. A non-negative amount is
     * required.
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

    /*
     * Restores health to its maximum. Game calls this when a level (re)starts so
     * the player begins every level at full HP (including a retry after defeat).
     */
    public void refillHealth() {
        this.health = maxHealth;
    }

    //Methods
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

    /*
     * Moves the player in a straight line toward (targetX, targetY) at
     * baseSpeed (px/sec), advancing by at most baseSpeed * dt this tick.
     * There is no path finding: the player heads directly at the point and
     * snaps to it once within ARRIVAL_EPS, then stops. Returns true while a
     * move is still in progress, false once the player has reached (or is
     * already at) the target.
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

    /*
     * Hard-set the player's position and re-center its hitbox. Used by
     * PathFollower's collision rollback to restore a saved position exactly
     * (moveTowards can only step, not teleport).
     */
    @Override
    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
        updateHitbox();
    }

}
