Class Player.java used to hold player cordinates and then let them move around. 

First Prompt:
In Player.java x and y is the cordinate of the players center in their sprite. Write publicMovePlayer() which take the change in the movement of x and y which can be -1, 0, 1 to change the cordinate. How much to change will depend on the speed. 

    public void movePlayer(int xChange, int yChange) {
        this.x += xChange * this.baseSpeed;
        this.y += yChange * this.baseSpeed;
    }

Second Prompt: 
because the game update every dt(a given time) we need to account for that. Change movement to also account for time since last update

    public void movePlayer(int xChange, int yChange, double dt) {
        this.x += xChange * this.baseSpeed * dt;
        this.y += yChange * this.baseSpeed * dt;
    }
