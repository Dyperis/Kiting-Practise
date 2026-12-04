public class Player {
    private Double x;
    private Double y;
    private Double baseSpeed;
    private static final double ARRIVAL_EPS = 0.5;

    public Player(Double x, Double y){
        this.x = x;
        this.y = y;
        this.baseSpeed = 250.0;
    }
    
    //Getters
    public Double getBaseSpeed(){
        return  this.baseSpeed;
    }
    public Double getX(){
        return  this.x;
    }
    public Double getY(){
        return this.y;
    }

    //Setters
    public void speedUp(double speed) {
        this.baseSpeed = speed;
    }

    //Methods
    public void movePlayer(int xChange, int yChange, double dt) {
        this.x += xChange * this.baseSpeed * dt;
        this.y += yChange * this.baseSpeed * dt;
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
        return true;
    }

}
