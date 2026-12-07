import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Game {
    // How the player is steered: keyboard (WASD) or click-to-move (MOUSE).
    public enum ControlMode {
        WASD, MOUSE
    }

    // High-level flow of a run. TITLE is the home screen shown first: the world is
    // not built and nothing runs until the player presses Enter (which loads level
    // 1). PLAYING runs the simulation; LEVEL_CLEARED shows a banner for a couple of
    // seconds before auto-advancing; DEFEAT and VICTORY wait for the R key to retry
    // / restart. In every non-PLAYING state there is no movement, no attacking, and
    // no enemy updates, but the panel keeps drawing.
    public enum GameState {
        TITLE, PLAYING, LEVEL_CLEARED, DEFEAT, VICTORY
    }

    // ---- Level progression --------------------------------------------------
    // One Level = one map plus its enemy roster. enemyCount is the total; meleeCount
    // of them are Melee and the remainder are Ranged (so later levels carry more
    // ranged by using a smaller meleeCount fraction).
    public static class Level {
        public final GameMap map;
        public final int enemyCount;
        public final int meleeCount;

        public Level(GameMap map, int enemyCount, int meleeCount) {
            this.map = map;
            this.enemyCount = enemyCount;
            this.meleeCount = meleeCount;
        }
    }

    // The level table, played in order:
    //   L1 MAP_03, 4 enemies (2 melee / 2 ranged)
    //   L2 MAP_01, 7 enemies (2 melee / 5 ranged)
    //   L3 MAP_02, 10 enemies (3 melee / 7 ranged)  -> more ranged as levels rise
    public static final Level[] LEVELS = {
        new Level(GameMap.fromText(Maps.MAP_03), 4, 2),
        new Level(GameMap.fromText(Maps.MAP_01), 7, 2),
        new Level(GameMap.fromText(Maps.MAP_02), 10, 3)
    };

    // Seconds the "Level N cleared" banner stays up before the next level loads.
    private static final double LEVEL_CLEAR_DELAY = 2.0;

    // Index into LEVELS of the level currently shown/retried.
    private int levelIndex = 0;
    // Current flow state (starts on the home screen so nothing runs until Enter).
    private GameState state = GameState.TITLE;
    // Counts down the LEVEL_CLEARED pause in seconds.
    private double levelClearTimer = 0.0;
    // Shared randomness for enemy placement.
    private final Random rng = new Random();

    // Enemy movement speeds (px/sec), matching the original demo spawn.
    private static final double MELEE_SPEED = 160.0;
    private static final double RANGED_SPEED = 120.0;

    private Player player;
    // The world whose solid tiles (TileType.WALL) block movement. Game owns the
    // collision rule: after an actor moves, if its hitbox overlaps a wall tile
    // the move is undone. Null means free movement with no collision.
    private GameMap map;

    // Every live enemy. Game is the single owner of this list; the panel reads
    // it (getEnemies) to draw them and the simulation advances them each tick.
    private final List<Enemy> enemies = new ArrayList<>();

    // True for the tick in which any enemy's hitbox overlapped the player's.
    // Recomputed every update so the panel can flash/track a "hit" event.
    private boolean touched = false;

    // ---- Bush stealth -------------------------------------------------------
    // While the player is hidden in a bush, every enemy stops where it is.
    // The player's hidden state on the PREVIOUS tick, so we can detect the
    // hidden->visible edge and force an immediate enemy re-path on it.
    private boolean wasHidden = false;
    // The player's CURRENT-tick hidden state (center on a BUSH). Cached from
    // isHidden() during update so both the enemy loop and the panel render see
    // the same value for this tick.
    private boolean hidden = false;

    // Current steering scheme (defaults to keyboard so behavior is unchanged).
    private ControlMode mode = ControlMode.WASD;
    // Where the player is heading in MOUSE mode; targetX/targetY are the final
    // clicked destination (they also drive the guide line). The A* route is
    // owned by playerFollower, the same PathFollower the enemies use to chase.
    private double targetX;
    private double targetY;
    private boolean hasTarget = false;
    // Not final: a fresh follower is installed on every level load so any stale
    // click-to-move route is discarded (PathFollower exposes no clear method).
    private PathFollower playerFollower = new PathFollower();

    // ---- Player attack (homing arrow) --------------------------------------
    // Seconds before the next arrow may be fired. Ticked down every update();
    // tryAttack only fires when it has reached 0.
    private double attackCooldown = 0.0;
    // Every arrow currently in flight. Game owns this list; the panel reads it
    // (getArrows) to draw them and update() advances and removes them each tick.
    private final List<Arrow> arrows = new ArrayList<>();
    // ---- Enemy attack (homing ice-ball) ------------------------------------
    // Every ice-ball a ranged enemy has thrown and that is still in flight.
    // Mirrors the arrows list: Game owns it, the panel draws it (getIceBalls),
    // and update() advances, resolves hits on the player, and removes each tick.
    private final List<IceBall> iceBalls = new ArrayList<>();
    // The most recent WASD input deltas, remembered from update() so tryAttack
    // (called from a key press, between ticks) can tell if a move key is held.
    private int lastXChange = 0;
    private int lastYChange = 0;
    // Tunable attack settings.
    private static final double ATTACK_COOLDOWN = 1.0;    // seconds between shots
    private static final double ARROW_SPEED = 650.0;      // px/sec (faster than enemies)
    private static final double ARROW_DAMAGE = 10.0;      // enemy HP removed per arrow
    private static final double ATTACK_RANGE = 600.0;     // player-center -> target-center
    private static final double CURSOR_HIT_RADIUS = 48.0; // fallback target pickup radius
    private static final double LOS_SAMPLE_STEP = 8.0;    // line-of-sight sample spacing

    // Builds a game that owns the whole level progression. It starts on the TITLE
    // home screen: no level is built yet and nothing advances until Enter (which
    // loads level 1). The player's construct-time coordinates are ignored;
    // loadLevel repositions it to the level's map center.
    public Game(Player player) {
        this.player = player;
        this.state = GameState.TITLE;
    }

    public Player getPlayer() {
        return  this.player;
    }

    // The current level's map, for the panel to detect a level change and bake a
    // fresh map image for it.
    public GameMap getMap() {
        return this.map;
    }

    // The current flow state, for the panel to decide whether/how to draw a banner.
    public GameState getState() {
        return this.state;
    }

    // 1-based level number for on-screen text ("Level N cleared").
    public int getLevelNumber() {
        return this.levelIndex + 1;
    }

    /*
     * Rebuilds the entire world for level {@code index} from scratch: swaps in the
     * level's map, moves the player to its center with full HP, clears every arrow
     * and ice-ball and the click-to-move path, and spawns the level's enemies at
     * random ground tiles (ground, hitbox clear, at least 8 tiles from the player).
     * Leaves the game in PLAYING.
     */
    private void loadLevel(int index) {
        levelIndex = index;
        Level level = LEVELS[index];
        this.map = level.map;

        // Player at the map center, HP refilled to full for the new attempt.
        player.setPosition(map.getWidth() / 2.0, map.getHeight() / 2.0);
        player.refillHealth();

        // Clear all transient state so the level begins clean.
        arrows.clear();
        iceBalls.clear();
        enemies.clear();
        hasTarget = false;
        targetX = 0;
        targetY = 0;
        playerFollower = new PathFollower();
        attackCooldown = 0;
        touched = false;
        hidden = false;
        wasHidden = false;

        // Spawn the roster: meleeCount melee enemies, the rest ranged.
        int tile = map.getTileSize();
        double minDist = 8 * tile;
        for (int i = 0; i < level.enemyCount; i++) {
            Enemy enemy = (i < level.meleeCount)
                    ? new Enemy.Melee(0, 0, MELEE_SPEED)
                    : new Enemy.Ranged(0, 0, RANGED_SPEED);
            placeRandomly(enemy, player.getX(), player.getY(), minDist);
            enemies.add(enemy);
        }

        state = GameState.PLAYING;
    }

    /*
     * Moves the enemy to the center of a random GROUND tile where its whole
     * hitbox is clear of walls and that is at least minDist pixels from
     * (avoidX, avoidY). Border rows and columns are skipped. Gives up after
     * 1000 tries and leaves the enemy where it is. (Ported from the old Main.)
     */
    private void placeRandomly(Enemy enemy, double avoidX, double avoidY,
                               double minDist) {
        int tile = map.getTileSize();
        double startX = enemy.getX();
        double startY = enemy.getY();
        for (int attempt = 0; attempt < 1000; attempt++) {
            int row = 1 + rng.nextInt(map.getRows() - 2);
            int col = 1 + rng.nextInt(map.getCols() - 2);
            if (map.getTile(row, col) != TileType.GROUND) {
                continue;
            }
            double cx = col * tile + tile / 2.0;
            double cy = row * tile + tile / 2.0;
            double dx = cx - avoidX;
            double dy = cy - avoidY;
            if (Math.sqrt(dx * dx + dy * dy) < minDist) {
                continue;
            }
            enemy.setPosition(cx, cy);
            if (!map.collidesWithSolid(enemy.getHitbox())) {
                return;
            }
        }
        enemy.setPosition(startX, startY);
    }

    // Enter key: from the TITLE home screen, build level 1 and start playing.
    // Ignored in every other state.
    public void onEnterPressed() {
        if (state == GameState.TITLE) {
            loadLevel(0);
        }
    }

    /*
     * R key: on DEFEAT, retry the current level; on VICTORY, restart from the
     * first level. Ignored otherwise.
     */
    public void onRPressed() {
        if (state == GameState.DEFEAT) {
            loadLevel(levelIndex);
        } else if (state == GameState.VICTORY) {
            loadLevel(0);
        }
    }

    // The live enemies, for the panel to render and for tests to inspect.
    public List<Enemy> getEnemies() {
        return this.enemies;
    }

    // Registers an enemy with the simulation. Returns it for convenience.
    public Enemy addEnemy(Enemy enemy) {
        enemies.add(enemy);
        return enemy;
    }

    // True if an enemy is currently overlapping the player this tick.
    public boolean isTouched() {
        return this.touched;
    }

    // True for the tick in which the player is concealed (center on a BUSH).
    // Set during update() from a fresh isHidden() check; the panel reads it to
    // fade the player sprite.
    public boolean isPlayerHidden() {
        return this.hidden;
    }

    /*
     * True when the player is hidden from enemies: the single tile under the
     * player's CENTER is a BUSH. Computed fresh on demand via the map's pixel
     * lookup — there is no timer or hysteresis, so leaving the bush makes the
     * player visible again on the very next tick. A null map (free movement)
     * can never conceal anyone.
     */
    public boolean isHidden() {
        if (map == null) {
            return false;
        }
        return map.getTileAtPixel(player.getX(), player.getY()) == TileType.BUSH;
    }


    // Getters the GamePanel uses to render the mouse-move guide line.
    public ControlMode getMode() {
        return this.mode;
    }

    public boolean isHasTarget() {
        return this.hasTarget;
    }

    public double getTargetX() {
        return this.targetX;
    }

    public double getTargetY() {
        return this.targetY;
    }

    // Switches the steering scheme. Clearing any pending target so a stale
    // click doesn't keep moving the player after the mode changes.
    public void setMode(ControlMode mode) {
        this.mode = mode;
        this.hasTarget = false;
    }

    // Records a click-to-move destination (panel/world pixel coordinates) and
    // hands it to the player's PathFollower, which plans the A* route on its
    // next update tick.
    public void setMouseTarget(double x, double y) {
        if (state != GameState.PLAYING) {
            return;
        }
        this.targetX = x;
        this.targetY = y;
        this.hasTarget = true;
        playerFollower.setGoal(x, y);
    }

    /*
     * Runs one tick of the game.
     * Called continuously by the GamePanel timer (not tied to key presses),
     * so the game never pauses when the player is idle.
     *
     * Order: (1) move the player, (2) advance every enemy (each chases via its
     * own PathFollower), (3) resolve collisions. Enemy path-following already
     * avoids walls internally (PathFollower's save/move/restore), so here we
     * only roll the player back out of walls it might have entered this tick
     * and record whether any enemy made contact.
     */
    public void update(double dt, int xChange, int yChange) {
        // ---- Level flow gate: only PLAYING advances the simulation -----------
        // LEVEL_CLEARED just counts down its banner and auto-loads the next level;
        // TITLE / DEFEAT / VICTORY freeze completely (the panel still repaints).
        if (state == GameState.LEVEL_CLEARED) {
            levelClearTimer -= dt;
            if (levelClearTimer <= 0) {
                loadLevel(levelIndex + 1);
            }
            return;
        }
        if (state != GameState.PLAYING) {
            return;
        }
        // Effective speed = baseSpeed * terrain factor. The factor is chosen
        // every frame from the single tile under the player's CENTER: standing
        // in a RIVER halves speed (0.5), any other tile is full speed (1.0).
        // baseSpeed itself is never altered here, so leaving the river restores
        // full speed automatically on the next frame (no "exit river" logic).
        double factor = 1.0;
        if (map != null) {
            int tile = map.getTileSize();
            int row = (int) Math.floor(player.getY() / tile);
            int col = (int) Math.floor(player.getX() / tile);
            if (map.inBounds(row, col)
                    && map.getTile(row, col) == TileType.RIVER) {
                factor = 0.5;
            }
        }
        // Scaling the timestep scales the per-frame move (baseSpeed * moveDt)
        // by the terrain factor without changing baseSpeed.
        double moveDt = dt * factor;

        // Remember this tick's movement intent so tryAttack (which fires on a
        // key press, between ticks) can enforce "no shot while moving" in WASD.
        lastXChange = xChange;
        lastYChange = yChange;
        // Tick down the attack cooldown so the next shot becomes available.
        if (attackCooldown > 0) {
            attackCooldown -= dt;
        }

        double startPX = player.getX();
        double startPY = player.getY();
        if (mode == ControlMode.MOUSE) {
            // The player follows the A* route through the shared PathFollower,
            // exactly like the enemies. hasTarget tracks whether a route is
            // still being walked.
            if (hasTarget) {
                playerFollower.update(map, player, moveDt);
                hasTarget = playerFollower.hasGoal();
            }
        } else {
            player.movePlayer(xChange, yChange, moveDt);
            // Undo the move if it pushed the player into a wall.
            if (map != null && map.collidesWithSolid(player.getHitbox())) {
                player.movePlayer(-xChange, -yChange, moveDt);
            }
        }
        // Drive the walk/idle flipbook from the player's NET move this tick: it
        // animates only when it actually relocated (so a wall-blocked move that
        // rolls back to start reads as idle), and pdx sets left/right facing.
        double pdx = player.getX() - startPX;
        double pdy = player.getY() - startPY;
        player.updateAnimation(dt, (pdx * pdx + pdy * pdy) > 0.0001, pdx);

        // ---- Bush stealth: decide whether the player is concealed this tick ----
        // hidden is computed fresh every tick from the tile under the player's
        // CENTER (no timer). While hidden, enemies stop where they are.
        hidden = isHidden();

        // When the player comes out of a bush, every enemy re-paths to them
        // immediately instead of waiting for the normal 0.4 s cadence. Going
        // INTO a bush needs nothing here: Enemy.update freezes while hidden.
        boolean justVisible = !hidden && wasHidden;
        if (justVisible) {
            for (int i = 0; i < enemies.size(); i++) {
                enemies.get(i).repathTo(player.getX(), player.getY());
            }
        }

        // Advance enemies (each chases the player with its own PathFollower),
        // resolve contact damage, and drive ranged fire. Game is the single
        // authority that DECIDES when anything takes damage.
        //   - touched: raised if any enemy box overlaps the player's box this
        //     tick, EXCEPT while hidden (a bush touch doesn't count as a hit).
        //   - melee contact: an overlapping melee enemy drains player health,
        //     but only when its own attack cooldown has elapsed — so a continuous
        //     touch damages once per cooldown, not every single frame.
        //   - ranged fire: a Ranged enemy throws a homing ice-ball at the player
        //     every ATTACK_COOLDOWN-of-its-own seconds while within SHOOT_RANGE
        //     (and with clear line of sight).
        touched = false;
        for (int i = 0; i < enemies.size(); i++) {
            Enemy enemy = enemies.get(i);
            enemy.update(map, player, hidden, dt);

            if (hidden) {
                continue;
            }
            if (player.getHitbox().overlaps(enemy.getHitbox())) {
                touched = true;
                // Only MELEE enemies deal contact damage, on their own cooldown
                // (so a sustained touch drains health once per cooldown, not every
                // frame). Ranged enemies hurt the player via ice-balls, not touch.
                if (enemy instanceof Enemy.Melee && enemy.attackReady()) {
                    player.takeDamage(enemy.getAttackDamage());
                    enemy.startAttack();
                }
            }
            // Ranged fire: throw an ice-ball on the enemy's cadence when the
            // player is within range and visible (line of sight clear).
            if (enemy instanceof Enemy.Ranged ranged
                    && enemy.attackReady()
                    && withinRange(ranged, Enemy.Ranged.SHOOT_RANGE)
                    && hasLineOfSight(enemy.getX(), enemy.getY(),
                            player.getX(), player.getY())) {
                iceBalls.add(new IceBall(enemy.getX(), enemy.getY(),
                        Enemy.Ranged.ICE_BALL_SPEED, player,
                        ranged.getAttackDamage(), map));
                enemy.startAttack();
            }
        }

        // Advance every in-flight arrow (each homes on its target) and apply
        // damage. An arrow whose target is no longer a live enemy simply dies;
        // one whose tip overlaps its target deals its damage, prints "enemy hit",
        // and dies. Dead enemies are pruned after this loop.
        for (int i = arrows.size() - 1; i >= 0; i--) {
            Arrow arrow = arrows.get(i);
            if (!enemies.contains(arrow.getTarget())) {
                arrows.remove(i);
                continue;
            }
            arrow.update(dt);
            if (arrow.hasHit()) {
                System.out.println("enemy hit");
                arrow.getTarget().takeDamage(arrow.getDamage());
                arrows.remove(i);
            }
        }
        // Remove enemies killed by arrows this tick.
        enemies.removeIf(Enemy::isDead);

        // Advance every in-flight ice-ball and apply damage. Each ball followed
        // a route planned ONCE at throw time (Pathfinder A*) and never re-paths,
        // so a player who moves after the throw makes the ball keep going to
        // where they WERE. A ball retires on a hit, when the player is dead, or
        // when it finishes its route / times out without connecting (a miss).
        for (int i = iceBalls.size() - 1; i >= 0; i--) {
            IceBall ball = iceBalls.get(i);
            ball.update(dt);
            if (ball.hasHit()) {
                System.out.println("player hit");
                player.takeDamage(ball.getDamage());
                iceBalls.remove(i);
            } else if (ball.shouldExpire() || player.isDead()) {
                iceBalls.remove(i);
            }
        }

        // Remember this tick's visibility so the next tick can spot transitions.
        wasHidden = hidden;

        // ---- Level flow: resolve win/lose now that this tick's damage is in. ---
        // Death is checked FIRST; a level is only cleared when nobody is left.
        if (player.isDead()) {
            state = GameState.DEFEAT;
        } else if (enemies.isEmpty()) {
            if (levelIndex >= LEVELS.length - 1) {
                state = GameState.VICTORY;
            } else {
                state = GameState.LEVEL_CLEARED;
                levelClearTimer = LEVEL_CLEAR_DELAY;
            }
        }
    }

    /*
     * True when the straight-line distance from {@code enemy}'s center to the
     * player's center is at most {@code range} pixels. Used to gate ranged fire.
     */
    private boolean withinRange(Enemy enemy, double range) {
        double dx = player.getX() - enemy.getX();
        double dy = player.getY() - enemy.getY();
        return Math.sqrt(dx * dx + dy * dy) <= range;
    }

    // ---- Attack ------------------------------------------------------------

    // The in-flight arrows, for the panel to render and for tests to inspect.
    public List<Arrow> getArrows() {
        return this.arrows;
    }

    // The in-flight ice-balls, for the panel to render and tests to inspect.
    public List<IceBall> getIceBalls() {
        return this.iceBalls;
    }

    /*
     * Attempts to fire one homing arrow at the enemy nearest the cursor,
     * applying every firing rule. Returns true only if an arrow was spawned.
     *
     * Order of checks (any failure means nothing happens):
     *   1. the attack cooldown must have elapsed;
     *   2. in WASD mode the player must not be moving (a move key held);
     *   3. the player must not be hidden in a bush;
     *   4. a target enemy must exist at/near the cursor;
     *   5. that target must be within ATTACK_RANGE of the player (checked now);
     *   6. a wall-free line of sight must run player -> target.
     * In MOUSE mode a valid shot first clears the click-move path so the player
     * stands still while firing. On success the cooldown is armed and an arrow
     * is spawned from the player's center heading for the chosen target.
     */
    public boolean tryAttack(double cursorX, double cursorY) {
        if (state != GameState.PLAYING) {
            return false;
        }
        if (attackCooldown > 0) {
            return false;
        }
        // Can't shoot while moving. In WASD that's any held move key (remembered
        // from the last update). MOUSE mode instead halts the player, then shoots.
        if (mode == ControlMode.WASD && (lastXChange != 0 || lastYChange != 0)) {
            return false;
        }
        if (hidden) {
            return false;
        }
        Enemy target = pickTarget(cursorX, cursorY);
        if (target == null) {
            return false;
        }
        double ddx = target.getX() - player.getX();
        double ddy = target.getY() - player.getY();
        if (Math.sqrt(ddx * ddx + ddy * ddy) > ATTACK_RANGE) {
            return false;
        }
        if (!hasLineOfSight(player.getX(), player.getY(),
                target.getX(), target.getY())) {
            return false;
        }
        // All checks passed. MOUSE mode: stop the walk so the shot is stationary.
        if (mode == ControlMode.MOUSE) {
            hasTarget = false;
        }
        attackCooldown = ATTACK_COOLDOWN;
        arrows.add(new Arrow(player.getX(), player.getY(), ARROW_SPEED, target,
                ARROW_DAMAGE));
        return true;
    }

    /*
     * Chooses the enemy to shoot for a cursor at (cursorX, cursorY): the first
     * enemy whose hitbox contains the cursor; otherwise the closest enemy within
     * CURSOR_HIT_RADIUS of the cursor. Null when no enemy satisfies either.
     */
    private Enemy pickTarget(double cursorX, double cursorY) {
        // Prefer an enemy the cursor is directly over (inside its hitbox).
        for (int i = 0; i < enemies.size(); i++) {
            Enemy enemy = enemies.get(i);
            Hitbox hb = enemy.getHitbox();
            if (cursorX >= hb.left() && cursorX <= hb.right()
                    && cursorY >= hb.top() && cursorY <= hb.bottom()) {
                return enemy;
            }
        }
        // Fallback: nearest enemy center within the pickup radius.
        Enemy best = null;
        double bestDist = CURSOR_HIT_RADIUS;
        for (int i = 0; i < enemies.size(); i++) {
            Enemy enemy = enemies.get(i);
            double dx = enemy.getX() - cursorX;
            double dy = enemy.getY() - cursorY;
            double dist = Math.sqrt(dx * dx + dy * dy);
            if (dist <= bestDist) {
                bestDist = dist;
                best = enemy;
            }
        }
        return best;
    }

    /*
     * True when no WALL tile sits on the straight segment from (x0, y0) to
     * (x1, y1). The segment is sampled every ~LOS_SAMPLE_STEP pixels (both
     * endpoints included) via the map's pixel lookup; any WALL blocks the shot.
     * With no map loaded, nothing can block a line, so it is always clear.
     */
    private boolean hasLineOfSight(double x0, double y0, double x1, double y1) {
        if (map == null) {
            return true;
        }
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dist = Math.sqrt(dx * dx + dy * dy);
        int steps = (int) Math.ceil(dist / LOS_SAMPLE_STEP);
        for (int i = 0; i <= steps; i++) {
            double t = (steps == 0) ? 0.0 : (double) i / steps;
            if (map.getTileAtPixel(x0 + dx * t, y0 + dy * t) == TileType.WALL) {
                return false;
            }
        }
        return true;
    }

}
