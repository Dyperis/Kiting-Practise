public class Game {
    private Player player;
    // private int level;
    // private Map map;
    // private Projectile projectile;
    // private String status;
    // private 

    public Game(Player player) {
        this.player = player;
    }

    public Player getPlayer() {
        return  this.player;
    }

    /*
     * Runs one tick of the game.
     * Called continuously by the GamePanel timer (not tied to key presses),
     * so the game never pauses when the player is idle. When no keys are
     * pressed, xChange and yChange are 0 and the player simply stays put.
     * Negative values move the player backward (left/up).
     */
    public void update(double dt, int xChange, int yChange) {
        player.movePlayer(xChange, yChange, dt);
    }

}
