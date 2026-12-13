import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Game class
 * Owns the whole simulation and level progression: the player, the current map,
 * the live enemies, in-flight arrows/ice-balls, ground and held boosts, the
 * active boost effects, and the flow state (title / playing / paused / cleared
 * / defeat / victory). It applies the collision and combat rules each tick; the
 * {@link GamePanel} only reads its state to render and forwards input here.
 *
 * @author Dang Phan
 * @version December 8, 2026
 */
public class Game {
    /**
     * How the player is steered: keyboard (WASD) or click-to-move (MOUSE).
     */
    public enum ControlMode {
        WASD, MOUSE
    }

    /**
     * High-level flow of a run. TITLE is the home screen shown first: the world is
     * not built and nothing runs until the player presses Enter (which loads level
     * 1). PLAYING runs the simulation; PAUSED freezes it (Esc toggles PLAYING and
     * PAUSED, and the panel shows a popup with resume / restart / quit options);
     * LEVEL_CLEARED shows a banner for a couple of seconds before auto-advancing;
     * DEFEAT and VICTORY wait for R / Enter to retry the stage or start a new run.
     * In every non-PLAYING state there is no movement, no attacking, and no enemy
     * updates, but the panel keeps drawing.
     */
    public enum GameState {
        TITLE, PLAYING, PAUSED, LEVEL_CLEARED, DEFEAT, VICTORY
    }

    /**
     * One Level = one map plus its enemy roster. enemyCount is the total; meleeCount
     * of them are Melee and the remainder are Ranged (so later levels carry more
     * ranged by using a smaller meleeCount fraction).
     */
    public static class Level {
        /** The map this level is played on. */
        public final GameMap map;
        /** The total number of enemies to spawn. */
        public final int enemyCount;
        /** How many of the enemies are Melee (the rest are Ranged). */
        public final int meleeCount;

        /**
         * Constructs a level entry from its map and enemy roster counts.
         *
         * @param map        the map this level is played on
         * @param enemyCount the total number of enemies to spawn
         * @param meleeCount how many of the enemies are Melee (the rest are Ranged)
         */
        public Level(GameMap map, int enemyCount, int meleeCount) {
            this.map = map;
            this.enemyCount = enemyCount;
            this.meleeCount = meleeCount;
        }
    }

    /**
     * The level table, played in order:
     *   L1 MAP_03, 4 enemies (2 melee / 2 ranged)
     *   L2 MAP_01, 7 enemies (2 melee / 5 ranged)
     *   L3 MAP_02, 10 enemies (3 melee / 7 ranged)  -> more ranged as levels rise
     */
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
    // ---- Boosts -------------------------------------------------------------
    // Boosts lying on the ground, awaiting pickup. Mirrors the arrows/iceBalls
    // lists: Game owns it, the panel draws it (getBoosts), and update() spawns,
    // expires, and picks up entries each tick.
    private final List<Boost> boosts = new ArrayList<>();
    // The player's three held boost slots (slot 0 = key 1, etc.). A slot holds a
    // picked-up Boost until it is used (useBoost empties it) or the level resets.
    private final Boost[] heldBoosts = new Boost[3];
    // Counts down the next ground-boost spawn in seconds (random placement rule
    // shared with enemy spawning: placed by placeBoostRandomly on a random
    // clear GROUND tile).
    private double boostSpawnTimer = 0.0;
    // Tunable boost settings.
    private static final double BOOST_SPAWN_INTERVAL = 5.0;  // seconds between spawns
    private static final double BOOST_LIFETIME = 5.0;        // seconds a ground boost lasts
    // ---- Boost effects (Ghost, Rage) ------------------------------------------
    // Seconds remaining on each active timed effect (0 while inactive). Both are
    // (re)started to BOOST_EFFECT_DURATION when their boost is used and count down
    // with dt in update(), only while PLAYING; loadLevel resets them. Re-using the
    // same timed boost while it is active just resets its timer (no stacking).
    private double ghostTimer = 0.0;
    private double rageTimer = 0.0;
    private static final double BOOST_EFFECT_DURATION = 5.0; // seconds a timed boost lasts once used
    private static final double GHOST_SPEED_FACTOR = 1.3;    // Ghost: player moves 30% faster
    private static final double RAGE_DAMAGE_FACTOR = 1.2;    // Rage: arrows created while active deal ARROW_DAMAGE * 1.2
    // ---- Boost effect (Dash) ----------------------------------------------------
    // While dashTimer > 0 the player is dashing: each update() tick advances it
    // DASH_SPEED px/sec along (dashDirX, dashDirY), a unit vector from the player
    // toward the cursor captured when the boost was used. The dash covers
    // DASH_SPEED * DASH_DURATION = 192 px in 0.2 s and ignores the river factor
    // (it steps with raw dt, not moveDt). Every dash step uses the normal
    // collision rule (save x/y, move, restore if map.collidesWithSolid); a blocked
    // step ends the dash early where the player stands. During a dash, WASD and
    // click-to-move are ignored and attacking is blocked; starting a dash cancels
    // any click-to-move path. loadLevel resets the dash.
    private double dashTimer = 0.0;
    private double dashDirX = 0.0;
    private double dashDirY = 0.0;
    private static final double DASH_SPEED = 960.0;     // px/sec while dashing
    private static final double DASH_DURATION = 0.2;    // seconds (960 * 0.2 = 192 px = 6 tiles)
    private static final double DASH_MIN_CURSOR_DIST = 1.0; // cursor nearer than this: boost not used
    // ---- Boost effect (Flash) ---------------------------------------------------
    // Flash is an instant teleport toward the cursor, up to FLASH_RANGE (128 px =
    // 4 tiles). It can cross walls, but the landing spot must be valid: the
    // player's hitbox fully inside the map and not overlapping a solid tile. If
    // the target spot is invalid, it is walked back toward the player FLASH_STEP
    // px at a time and the first valid spot is used; if none is valid farther than
    // FLASH_MIN_LAND px from the player, the flash does not happen and the boost
    // is not consumed. A successful flash cancels any click-to-move route.
    private static final double FLASH_RANGE = 128.0;    // max teleport distance in px
    private static final double FLASH_STEP = 4.0;       // px between stepped-back landing checks
    private static final double FLASH_MIN_LAND = 4.0;   // never land closer than this to the player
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

    /**
     * Builds a game that owns the whole level progression. It starts on the TITLE
     * home screen: no level is built yet and nothing advances until Enter (which
     * loads level 1). The player's construct-time coordinates are ignored;
     * loadLevel repositions it to the level's map center.
     *
     * @param player the player entity this game drives
     */
    public Game(Player player) {
        this.player = player;
        this.state = GameState.TITLE;
    }

    /**
     * Returns the player this game drives.
     *
     * @return the {@link Player}
     */
    public Player getPlayer() {
        return  this.player;
    }

    /**
     * Returns the current level's map, for the panel to detect a level change and
     * bake a fresh map image for it.
     *
     * @return the current {@link GameMap}
     */
    public GameMap getMap() {
        return this.map;
    }

    /**
     * Returns the current flow state, for the panel to decide whether/how to draw
     * a banner.
     *
     * @return the current {@link GameState}
     */
    public GameState getState() {
        return this.state;
    }

    /**
     * Returns the 1-based level number for on-screen text ("Level N cleared").
     *
     * @return the current level number (level index + 1)
     */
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
        boosts.clear();
        Arrays.fill(heldBoosts, null);
        boostSpawnTimer = BOOST_SPAWN_INTERVAL;
        ghostTimer = 0.0;
        rageTimer = 0.0;
        dashTimer = 0.0;
        dashDirX = 0.0;
        dashDirY = 0.0;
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

    /**
     * Enter key: from the TITLE home screen, build level 1 and start playing.
     * On DEFEAT or VICTORY it starts a brand-new run from the first level
     * (loadLevel resets HP, stage, enemies, arrows, ice-balls, ground and held
     * boosts, effect timers and the attack cooldown). Ignored otherwise.
     */
    public void onEnterPressed() {
        if (state == GameState.TITLE || state == GameState.DEFEAT
                || state == GameState.VICTORY) {
            loadLevel(0);
        }
    }

    /**
     * Esc key while PLAYING/PAUSED: moves PLAYING to PAUSED and PAUSED back to
     * PLAYING. The simulation only advances while PLAYING, so a paused game is
     * fully frozen (no movement, enemies, projectiles, cooldowns, boost timers
     * or spawns). Ignored in every other state.
     */
    public void togglePause() {
        if (state == GameState.PLAYING) {
            state = GameState.PAUSED;
        } else if (state == GameState.PAUSED) {
            state = GameState.PLAYING;
        }
    }

    /**
     * Rebuilds the current level from scratch (loadLevel at the current index),
     * as if it had just started. Only allowed while PAUSED (the pause menu's
     * "Restart level"); ignored otherwise.
     */
    public void restartLevel() {
        if (state == GameState.PAUSED) {
            loadLevel(levelIndex);
        }
    }

    /**
     * Restarts the whole run from the first level (loadLevel(0)). Only allowed
     * while PAUSED (the pause menu's "Restart game"); ignored otherwise.
     */
    public void restartGame() {
        if (state == GameState.PAUSED) {
            loadLevel(0);
        }
    }

    /**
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

    // N key (testing/grading shortcut): while PLAYING, skip to the next level the
    // same way clearing it does (loadLevel(levelIndex + 1)); on the last level it
    // goes straight to VICTORY. Ignored in every other state.
    public void onNPressed() {
        if (state == GameState.PLAYING) {
            if (levelIndex >= LEVELS.length - 1) {
                state = GameState.VICTORY;
            } else {
                loadLevel(levelIndex + 1);
            }
        }
    }

    /**
     * Returns the live enemies, for the panel to render and for tests to inspect.
     *
     * @return the list of currently living {@link Enemy} objects
     */
    public List<Enemy> getEnemies() {
        return this.enemies;
    }

    /**
     * Registers an enemy with the simulation.
     *
     * @param enemy the enemy to add
     * @return the added enemy, for convenience
     */
    public Enemy addEnemy(Enemy enemy) {
        enemies.add(enemy);
        return enemy;
    }

    /**
     * Reports whether an enemy is currently overlapping the player this tick.
     *
     * @return true if any enemy's hitbox overlaps the player's this tick
     */
    public boolean isTouched() {
        return this.touched;
    }

    /**
     * True for the tick in which the player is concealed (center on a BUSH).
     * Set during update() from a fresh isHidden() check; the panel reads it to
     * fade the player sprite.
     *
     * @return true while the player is currently hidden
     */
    public boolean isPlayerHidden() {
        return this.hidden;
    }

    /**
     * True when the player is hidden from enemies: the single tile under the
     * player's CENTER is a BUSH. Computed fresh on demand via the map's pixel
     * lookup — there is no timer or hysteresis, so leaving the bush makes the
     * player visible again on the very next tick. A null map (free movement)
     * can never conceal anyone.
     *
     * @return true if the tile under the player's center is a BUSH
     */
    public boolean isHidden() {
        if (map == null) {
            return false;
        }
        return map.getTileAtPixel(player.getX(), player.getY()) == TileType.BUSH;
    }

    /**
     * Returns the current steering scheme, used by the GamePanel to render the
     * mouse-move guide line.
     *
     * @return the current {@link ControlMode}
     */
    public ControlMode getMode() {
        return this.mode;
    }

    /**
     * Reports whether a click-to-move destination is currently pending.
     *
     * @return true if the player has a mouse-move target
     */
    public boolean isHasTarget() {
        return this.hasTarget;
    }

    /**
     * Returns the world-pixel x-coordinate of the current mouse-move target.
     *
     * @return the target x-coordinate
     */
    public double getTargetX() {
        return this.targetX;
    }

    /**
     * Returns the world-pixel y-coordinate of the current mouse-move target.
     *
     * @return the target y-coordinate
     */
    public double getTargetY() {
        return this.targetY;
    }

    /**
     * Switches the steering scheme, clearing any pending target so a stale
     * click doesn't keep moving the player after the mode changes.
     *
     * @param mode the new {@link ControlMode} to steer with
     */
    public void setMode(ControlMode mode) {
        this.mode = mode;
        this.hasTarget = false;
    }

    /**
     * Records a click-to-move destination (panel/world pixel coordinates) and
     * hands it to the player's PathFollower, which plans the A* route on its
     * next update tick. Ignored while a Dash is in progress: the dash owns the
     * player's movement until it ends.
     *
     * @param x the world-pixel x-coordinate of the destination
     * @param y the world-pixel y-coordinate of the destination
     */
    public void setMouseTarget(double x, double y) {
        if (state != GameState.PLAYING || dashTimer > 0) {
            return;
        }
        this.targetX = x;
        this.targetY = y;
        this.hasTarget = true;
        playerFollower.setGoal(x, y);
    }

    /**
     * Runs one tick of the game.
     * Called continuously by the GamePanel timer (not tied to key presses),
     * so the game never pauses when the player is idle.
     *
     * Order: (1) move the player, (2) advance every enemy (each chases via its
     * own PathFollower), (3) resolve collisions. Enemy path-following already
     * avoids walls internally (PathFollower's save/move/restore), so here we
     * only roll the player back out of walls it might have entered this tick
     * and record whether any enemy made contact.
     *
     * @param dt      the timestep in seconds since the last tick
     * @param xChange the horizontal input delta (-1, 0, or 1) for keyboard steering
     * @param yChange the vertical input delta (-1, 0, or 1) for keyboard steering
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
        // Tick down the timed boost effects while playing. They only advance in
        // PLAYING (this whole branch is gated on it) and reset in loadLevel. A
        // boost used while already active had its timer reset to full in
        // useBoost, so they never stack.
        if (ghostTimer > 0) {
            ghostTimer -= dt;
            if (ghostTimer < 0) {
                ghostTimer = 0;
            }
        }
        if (rageTimer > 0) {
            rageTimer -= dt;
            if (rageTimer < 0) {
                rageTimer = 0;
            }
        }
        // Effective speed = baseSpeed * factor. The factor starts at the terrain
        // value chosen every frame from the tile under the player's CENTER: a
        // RIVER halves speed (0.5), any other tile is full (1.0). While Ghost is
        // active it is multiplied by GHOST_SPEED_FACTOR (1.3) for the +30% speed.
        // baseSpeed itself is never altered, so a river is still slower with Ghost
        // (0.5 * 1.3) and leaving the river / running out of Ghost restores speed
        // automatically on the next frame.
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
        if (ghostTimer > 0) {
            factor *= GHOST_SPEED_FACTOR;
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
        if (dashTimer > 0) {
            // Dash overrides all normal steering: WASD and click-to-move are
            // ignored and the player is propelled along the saved direction.
            tickDash(dt);
        } else if (mode == ControlMode.MOUSE) {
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

        // ---- Boosts: spawn on a 5 s cadence, expire after 5 s, pick up on touch. ---
        // The spawn timer reuses the mob-spawn placement rule (random clear
        // GROUND tile). A ground boost whose 24x24 box overlaps the player is
        // moved into the first empty held slot (max 3); when all slots are full
        // the boost stays on the ground (and still expires).
        boostSpawnTimer -= dt;
        if (boostSpawnTimer <= 0) {
            boostSpawnTimer = BOOST_SPAWN_INTERVAL;
            spawnRandomBoost();
        }
        for (int i = boosts.size() - 1; i >= 0; i--) {
            Boost boost = boosts.get(i);
            if (boost.tick(dt)) {
                boosts.remove(i);
                continue;
            }
            if (player.getHitbox().overlaps(boost.getHitbox())) {
                int slot = firstEmptyBoostSlot();
                if (slot >= 0) {
                    heldBoosts[slot] = boost;
                    boosts.remove(i);
                }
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

    /**
     * Returns the in-flight arrows, for the panel to render and for tests to inspect.
     *
     * @return the list of {@link Arrow} objects currently in flight
     */
    public List<Arrow> getArrows() {
        return this.arrows;
    }

    /**
     * Returns the in-flight ice-balls, for the panel to render and tests to inspect.
     *
     * @return the list of {@link IceBall} objects currently in flight
     */
    public List<IceBall> getIceBalls() {
        return this.iceBalls;
    }

    /**
     * Returns the boosts lying on the ground, for the panel to render and tests to inspect.
     *
     * @return the list of {@link Boost} objects on the ground
     */
    public List<Boost> getBoosts() {
        return this.boosts;
    }

    /**
     * Returns the boost held in {@code slot} (0-2, used by keys 1-3), or null
     * when the slot is empty.
     *
     * @param slot the held-slot index (0-2)
     * @return the held {@link Boost}, or null if the slot is empty
     */
    public Boost getHeldBoost(int slot) {
        return heldBoosts[slot];
    }

    /**
     * Uses the boost held in {@code slot} (0-2, keys 1-3). Nothing happens when
     * the slot is empty, the index is out of range, or the game is not PLAYING
     * (boosts can only be used while playing). Heal applies its instant effect
     * through Boost.apply; (cursorX, cursorY) is the cursor in map pixels, which
     * the aimed boosts (Dash, Flash) use (Heal ignores it). Ghost and Rage instead
     * (re)start their effect timer here: using one while it is already active
     * just resets the countdown to BOOST_EFFECT_DURATION (no stacking). Dash
     * begins a 0.2 s, 192 px move toward the cursor (see tickDash); if the cursor
     * is on the player (closer than DASH_MIN_CURSOR_DIST) it is treated as a
     * mis-aim and the boost is NOT used up (the slot keeps it and nothing changes).
     * Flash instantly teleports toward the cursor (see teleportFlash): if no valid
     * landing spot exists the boost is NOT used up. The slot is emptied on every
     * successful use.
     *
     * @param slot    the held-slot index (0-2) to use
     * @param cursorX the world-pixel x-coordinate of the cursor at use time
     * @param cursorY the world-pixel y-coordinate of the cursor at use time
     */
    public void useBoost(int slot, double cursorX, double cursorY) {
        if (state != GameState.PLAYING || slot < 0 || slot >= heldBoosts.length) {
            return;
        }
        Boost boost = heldBoosts[slot];
        if (boost == null) {
            return;
        }
        switch (boost.getType()) {
            case GHOST:
                ghostTimer = BOOST_EFFECT_DURATION;
                break;
            case RAGE:
                rageTimer = BOOST_EFFECT_DURATION;
                break;
            case DASH: {
                double ddx = cursorX - player.getX();
                double ddy = cursorY - player.getY();
                double dist = Math.sqrt(ddx * ddx + ddy * ddy);
                // Cursor sitting on the player: nothing to dash toward, so the
                // boost stays in the slot (early return skips the emptying below).
                if (dist < DASH_MIN_CURSOR_DIST) {
                    return;
                }
                dashDirX = ddx / dist;
                dashDirY = ddy / dist;
                dashTimer = DASH_DURATION;
                // A dash cancels any click-to-move route.
                hasTarget = false;
                playerFollower = new PathFollower();
                break;
            }
            case FLASH: {
                // No valid landing spot: treat as a mis-aim and keep the boost
                // (the early return skips the slot-emptying below).
                if (!tryFlash(cursorX, cursorY)) {
                    return;
                }
                // A flash cancels any click-to-move route.
                hasTarget = false;
                playerFollower = new PathFollower();
                break;
            }
            default:
                boost.apply(player, cursorX, cursorY);
                break;
        }
        heldBoosts[slot] = null;
    }

    /*
     * Advances the active Dash by one tick. Moves the player along the saved
     * direction at DASH_SPEED for however much of the dash budget (dashTimer)
     * this tick consumes, i.e. step = DASH_SPEED * min(dt, dashTimer). Using the
     * consumed time (not the full dt) makes the total travel exactly
     * DASH_SPEED * DASH_DURATION = 192 px instead of overshooting on the last,
     * partial tick. The move uses the codebase's collision rule (save x/y, move,
     * restore if the new spot overlaps a solid tile) and ignores the river factor
     * (it spends real dt, not moveDt), so a dash is never slowed by water. A
     * blocked step rolls the player back and ends the dash early; otherwise it
     * ends once the budget runs out.
     */
    private void tickDash(double dt) {
        double used = (dashTimer < dt) ? dashTimer : dt;
        dashTimer -= used;
        if (dashTimer < 0) {
            dashTimer = 0;
        }
        double step = DASH_SPEED * used;
        double savedX = player.getX();
        double savedY = player.getY();
        player.setPosition(savedX + dashDirX * step, savedY + dashDirY * step);
        if (map != null && map.collidesWithSolid(player.getHitbox())) {
            player.setPosition(savedX, savedY);
            dashTimer = 0;
        }
    }

    /*
     * Performs a Flash teleport toward (cursorX, cursorY). The desired landing is
     * the cursor, clamped to FLASH_RANGE from the player. Starting there and
     * stepping back toward the player FLASH_STEP px at a time, the first spot
     * whose hitbox is fully inside the map and clear of solid tiles is used (so a
     * flash can cross walls). Returns true and leaves the player on that spot when
     * such a landing (more than FLASH_MIN_LAND px away) exists; otherwise restores
     * the player and returns false (the boost is not used up).
     */
    private boolean tryFlash(double cursorX, double cursorY) {
        if (map == null) {
            return false;
        }
        double dx = cursorX - player.getX();
        double dy = cursorY - player.getY();
        double dist = Math.sqrt(dx * dx + dy * dy);
        // Cursor on (or effectively at) the player: nothing to flash toward.
        if (dist <= FLASH_MIN_LAND) {
            return false;
        }
        double dirX = dx / dist;
        double dirY = dy / dist;
        double maxDist = (dist < FLASH_RANGE) ? dist : FLASH_RANGE;
        double savedX = player.getX();
        double savedY = player.getY();
        // Walk from the farthest allowed spot back toward the player, 4 px at a
        // time, and land on the first valid one (the target spot is checked first).
        for (double d = maxDist; d > FLASH_MIN_LAND; d -= FLASH_STEP) {
            player.setPosition(savedX + dirX * d, savedY + dirY * d);
            if (isFlashSpotValid()) {
                return true;
            }
        }
        player.setPosition(savedX, savedY);
        return false;
    }

    // True when the player's hitbox (at its current position) lies fully inside
    // the map and does not overlap any solid tile. Validates a Flash landing spot.
    private boolean isFlashSpotValid() {
        Hitbox hb = player.getHitbox();
        if (hb.left() < 0 || hb.top() < 0
                || hb.right() > map.getWidth() || hb.bottom() > map.getHeight()) {
            return false;
        }
        return !map.collidesWithSolid(hb);
    }

    /**
     * Returns the seconds remaining on the active Ghost effect (0 when inactive),
     * for the panel's "Ghost 3.2s" HUD label.
     *
     * @return the remaining Ghost duration in seconds
     */
    public double getGhostTimeRemaining() {
        return this.ghostTimer;
    }

    /**
     * Returns the seconds remaining on the active Rage effect (0 when inactive),
     * for the panel's "Rage 3.2s" HUD label.
     *
     * @return the remaining Rage duration in seconds
     */
    public double getRageTimeRemaining() {
        return this.rageTimer;
    }

    /**
     * Returns the seconds remaining on the active Dash (0 when not dashing), for
     * the panel's "Dashing" HUD indicator.
     *
     * @return the remaining Dash duration in seconds
     */
    public double getDashTimeRemaining() {
        return this.dashTimer;
    }

    // Index of the first empty held slot, or -1 when all three are full.
    private int firstEmptyBoostSlot() {
        for (int i = 0; i < heldBoosts.length; i++) {
            if (heldBoosts[i] == null) {
                return i;
            }
        }
        return -1;
    }

    /*
     * Spawns one boost at the center of a random GROUND tile whose 24x24 hitbox
     * is clear of walls, mirroring placeRandomly's mob-spawn placement rule
     * (border rows/columns skipped, give up after 1000 tries). The type is drawn
     * uniformly at random from every Boost.Type that exists, so new types spawn
     * without touching this method.
     */
    private void spawnRandomBoost() {
        if (map == null) {
            return;
        }
        Boost.Type[] types = Boost.Type.values();
        Boost.Type type = types[rng.nextInt(types.length)];
        Boost boost = new Boost(type, 0, 0, BOOST_LIFETIME);
        int tile = map.getTileSize();
        for (int attempt = 0; attempt < 1000; attempt++) {
            int row = 1 + rng.nextInt(map.getRows() - 2);
            int col = 1 + rng.nextInt(map.getCols() - 2);
            if (map.getTile(row, col) != TileType.GROUND) {
                continue;
            }
            double cx = col * tile + tile / 2.0;
            double cy = row * tile + tile / 2.0;
            boost.setPosition(cx, cy);
            if (!map.collidesWithSolid(boost.getHitbox())) {
                boosts.add(boost);
                return;
            }
        }
    }

    /**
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
     *
     * @param cursorX the world-pixel x-coordinate of the cursor
     * @param cursorY the world-pixel y-coordinate of the cursor
     * @return true only if an arrow was spawned
     */
    public boolean tryAttack(double cursorX, double cursorY) {
        if (state != GameState.PLAYING) {
            return false;
        }
        // No attacking while a Dash is in progress.
        if (dashTimer > 0) {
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
        // Rage: arrows CREATED while the effect is active get boosted damage
        // (ARROW_DAMAGE * RAGE_DAMAGE_FACTOR). The damage is baked into the arrow
        // at spawn, so arrows already in flight keep whatever damage they had.
        double damage = (rageTimer > 0) ? ARROW_DAMAGE * RAGE_DAMAGE_FACTOR
                : ARROW_DAMAGE;
        arrows.add(new Arrow(player.getX(), player.getY(), ARROW_SPEED, target,
                damage));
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