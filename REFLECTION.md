## Context
I needed to build Enemy.java so the game had something to kite: two enemy types, Melee and Ranged, that chase the player across the map using the same A* pathfinding as mouse control. Without enemies that could actually reach the player, none of the other mechanics (attacking, health, levels) could be tested.

## First Prompt
```
Create Enemy.java: 
-In there are two subclasses Melee and Ranged. 
-Use the same A* Pathfinding for mouse control for enemies to chase players. -Game hold a list of enemy. 
-Enemy Sprite can be find in Asset, also draw a red hitbox around them 
Dont change anything else
```

## Result
```java
public abstract class Enemy {
    private static final ArrayList<Enemy> enemies = new ArrayList<>();
    public static ArrayList<Enemy> getEnemies() {
        return enemies;
    }
}
```

Rejected: My prompt specifically said the list of enemies should be in Game, but Qwen put it in Enemy.java. The core idea is that Game handles all the in-game logic, while the other classes only store their own data and draw themselves.

## Second Prompt
```
List of ememy should be in Game.java instead. collision (save, move, restore) and the enemy-touches-player check to live in Game, and for path following to go into a shared PathFollower 
```

I added PathFollower because I realized that things like projectiles and mouse control also rely on following a path.

## Result
- Created PathFollower.java (shared A* waypoint following + save/move/restore collision rollback + Mover interface)
- Created Enemy.java (abstract base + Melee + Ranged, using PathFollower to chase, sprite + red hitbox drawing)
- Refactored Game.java: holds the enemy list, runs the enemy touch check, uses PathFollower for player mouse mode
- Refactored Player.java to implement Mover (added setPosition for an exact restore)
- Wired rendering/spawning (GamePanel + Main) so enemies appear with red hitboxes

When I tested this in game, mouse control was jittery on water tiles, and enemies didn't chase the player at all.

## Third Prompt
```
Path following is fully broken. On water tiles the sprite will get stuck. enemy is not chasing player at all.
```

## Result
Qwen's first version called setGoal() every tick, which reset the cooldown to 0, so A* re-planned every frame and the enemy kept snapping back. The fix was a new setTarget() without that reset.

Code changed in PathFollower.java:

```java
public void setGoal(double x, double y) {
    this.goalX = x;
    this.goalY = y;
    this.hasGoal = true;
    this.cooldown = 0;
}

public void setTarget(double x, double y) {
    this.goalX = x;
    this.goalY = y;
    this.hasGoal = true;
}
```

In Enemy.java, the enemy now calls setTarget every tick instead of setGoal:

```java
follower.setTarget(goal[0], goal[1]);
```

For the water bug: a new path started slightly behind the enemy, so on river tiles it kept walking back.

```java
private void pruneLeadingWaypoints(double cx, double cy) {
    while (waypoints.size() > 1 && index < waypoints.size() - 1) {
        Point2D.Double w = waypoints.get(index);
        if (Math.hypot(w.x - cx, w.y - cy) <= BACKWARD_PRUNE) {
            index++;
        } else {
            break;
        }
    }
}
```

## Verification
Ran Main and checked three things: the enemy sprites were drawn correctly, enemies chased me, and neither the player nor the enemies got stuck on water tiles anymore. All three worked.

## Recovery technique
I told Qwen what the issues were instead of guessing a fix, and let it diagnose them. This worked because Qwen wrote small test programs without the game window and traced the enemy's position, which showed it jumping back and forth between x = 49.81 and 48.00 instead of moving forward. That pointed straight at setGoal() resetting the path every tick.

## What I'd do differently
I would plan the code structure before prompting Qwen. PathFollower was an addition I had to make midway, and that made Qwen take a lot longer to respond during this step. I also should have debugged each of the bugs in three separate prompts rather than just one. Finally, I should have written a test like "enemy reaches the player" before accepting the change. That way, the test would have caught the errors early on, and I wouldn't have had to write tests afterward.
