public class Player {
    private Double x;
    private Double y;
    private Double baseSpeed;

    public Player(Double x, Double y){
        this.x = x;
        this.y = y;
        this.baseSpeed = 200.0;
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

}
