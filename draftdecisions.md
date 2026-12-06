# Draft Decisions (pick which ones go into DECISIONS.md)

JUnit TODO
- Hitbox: negative coords tileCols(32) -> {-1, 0}; zero-width box on boundary; setCenter moves edges, keeps size
- GameMap.fromText: valid map loads; uneven rows throws; unknown char throws (check exact message); null/empty throws
- GameMap.getTileAtPixel: river/ground lookup; negative coords -> null; past edge -> null
- collidesWithSolid: open ground false; touching wall by 1px true; off the map edge
- River: 125 px in river vs 250 on ground (dt = 1.0); speedUp(400) in river -> 200
- Undo: blocked move restores exact start position (WASD and MOUSE)

## Design Decisions

### Game loop runs on a timer, not on key presses (Step 2)
- **Decision:** A Swing `Timer` in `GamePanel` calls `game.update(dt)` and then `repaint()` every tick, whether or not a key is held. Key events only set held-key flags.
- **Why:** The AI's first plan called `update` once per key press (it took this from my own first prompt). I rejected it: with no input the whole game would freeze (enemies, projectiles and boost timers would stop), `dt` would have no meaning, and movement speed would depend on the OS key-repeat rate.

### Fixed timestep of 16 ms (Steps 2-3)
- **Decision:** `TICK_MS = 16` (about 60 FPS) and `DT = TICK_MS / 1000.0`. Every update advances the game by exactly `DT`; real elapsed time is not measured.
- **Why:** Predictable and easy to test (a test can call `update(DT)` a known number of times). Started at the starter's 64 ms, but at 250 px/s that is a 16 px jump per frame, which looked choppy.
- **Trade-off:** If the computer can't keep up, the game slows down instead of catching up. Considered 1 ms ticks and rejected them: the screen only refreshes about every 16.7 ms and Swing's Timer can't keep that pace.

### Speeds are in pixels per second
- **Decision:** `baseSpeed = 250.0` px/s; movement is `speed * dt`.
- **Why:** Keeps speeds independent of the tick rate, so changing `TICK_MS` doesn't change how fast things move. Every future speed (enemies, arrows, Ghost +30%) uses the same unit.

### Player x/y is the center of the sprite
- **Decision:** `Player` stores the center point. `PixelSprite.draw` converts it to the top-left corner (`x - width / 2`, `y - height / 2`) because `drawImage` draws from the corner.
- **Why:** Hitboxes become symmetric around x/y, distances between entities are center to center, and aiming starts from the player's center.
- **AI issue:** The AI drew the sprite with x/y as the corner even though `log.md` defines x/y as the center. Fixed by hand.

### PixelSprite is rendering only, drawn at a fixed 2x scale
- **Decision:** Nothing in `PixelSprite` is used for game logic. It only paints at the position it is given (synced from `Player`). `SCALE` is a constant 2 instead of `frameW / 300`.
- **Why:** With a window-based scale, resizing the window would change the sprite's size but not its hitbox, and a window under 300 px would make the sprite disappear. Removed the starter's bobbing animation by hand; walk cycles come in Step 12.

### WASD and MOUSE control are separate modes (Step 3)
- **Decision:** Buttons at the bottom switch between WASD and MOUSE. In MOUSE mode WASD is ignored and vice versa. Switching modes clears any click target.
- **Why:** Keeps the two schemes from fighting over the player, and a stale click can't keep moving the player after switching.

### Click-to-move goes in a straight line, snapping within 0.5 px (Step 3)
- **Decision:** `Player.moveTowards` moves toward the clicked point at `baseSpeed`, never overshoots (the last step is clamped to the remaining distance), and snaps to the target once within `ARRIVAL_EPS = 0.5` px.
- **Why:** The epsilon prevents dividing by zero when the player is exactly on the target and stops tiny floating-point moves that never end. 0.5 px is below what the screen can show because drawing rounds to whole pixels.
- **AI issue:** The AI used `ARRIVAL_EPS` and described it in a comment but never declared it, so the code didn't compile. Added it by hand.


### Aiming moved to Step 7
- **Decision:** Step 3 only uses the click coordinates for movement. Aiming with the mouse moves to Step 7 (attacks).
- **Why:** Aiming only matters once there are arrows, and those need hitboxes and terrain first.

### Steps reordered
- **Decision:** The map moved from Step 1 into the collision step (Step 4). Hitboxes (Step 6) now come before attacks (Step 7).
- **Why:** Arrows need hitboxes to hit anything, and Step 1 was only really "the player renders."

### 32 px tiles, 64 px sprites, 24x30 px hitbox (Step 4)
- **Decision:** The map is a grid of `TileType` (GROUND, WALL, RIVER, BUSH) with `TILE_SIZE = 32`, 25 x 17 tiles. Sprites are 32x32 PNGs drawn at 2x, so the player is drawn at 64x64. The player's hitbox is 24x30, centered on the sprite, and covers only the torso.
- **Why:**
  - 25 x 17 tiles fills the 800 px wide window (800 / 32 = 25) and leaves room at the bottom for the WASD/MOUSE toggle. That is enough space to kite, and the characters stay big on screen.
  - The hitbox is smaller than one tile in both directions, so the player fits through 1-tile gaps. The height is 30 instead of 32 to leave a little clearance.
  - A hitbox smaller than the art makes dodging feel fair: a near miss on the bow or ears doesn't count as a hit.
- **Alternatives considered:**
  - 64 px tiles (player = 1 tile, but only about 12 x 9 tiles, too cramped).
  - 32 px tiles with sprites at 1x (simplest pathfinding, but small characters).
  - Pixel-sized walls (rejected: about 480,000 cells for an 800x600 window makes pathfinding and collision slow, and maps can't be written by hand).
  - 64x64 hitbox (the whole image, transparent border included): too big to move through the map and unfair to dodge.
  - About 42x54 hitbox (matching the visible art): too tall for 1-tile gaps.
- **Consequences:**
  - Corridors and gaps in every level must be at least 1 tile wide.
  - Even though the hitbox is smaller than a tile, it can touch up to 2x2 tiles when it crosses a tile boundary. Collision has to check every tile from `tileRows`/`tileCols`, not just the tile at the player's center.
  - Enemy pathfinding has to check the enemy's whole hitbox at each step, because a path can run right next to a wall even in a wide corridor.
  - Hits on the ears, bow or arrow tips don't count, on purpose.
  - The hitbox is centered on the sprite. Moving it toward the feet later would need a y-offset in `updateHitbox`.


### Pathfinding will use A* (after Step 4)
- **Decision:** A* on the tile grid, built after wall collision works. The same search will be reused by the enemies.
- **Why:** A* supports different costs per tile, so rivers can cost more than ground. BFS can't do that.
- **Note:** A* by itself does not handle the player's size; that comes from the "can the 2x2 body stand here?" check on each neighbor.

## Open Decisions
- 4-direction or 8-direction pathfinding (sets the heuristic: Manhattan vs octile), and whether diagonals may cut wall corners.
- How much a river tile costs in A*, matched to how much rivers slow the player.
- Body-size check during the search vs. a precomputed grid with walls inflated.
- WASD diagonal movement is about 1.41x faster than straight movement. Keep it or normalize it?
- Bush rule: does "you can't hit them" mean the player can't attack from a bush, or arrows can't hit enemies standing in one?

Own Hitbox class instead of Rectangle2D.Double: controls whether touching edges count as overlap, and adds the tile-range method that wall collision needs

DECISIONS.md: one entry covering fullscreen with a scaled map (logic in map pixels, scale = smaller ratio, black bars, the map pre-drawn into an image to get rid of the seams), and MAP_03 at 44×24 with gaps at least 2 tiles wide so players can tell where they fit. Mark the old "25 x 17 for 800 px" entry as superseded.

### Rejected: first enemy implementation (Step 7)
- **What happened:** I rejected Qwen's changes because it put all of the enemy logic in Enemy.java, including the collision check and the enemy-touches-player check. My prompt asked for those game rules to stay in Game.java, the same way the player's movement is checked there, and for the waypoint following to go into a shared PathFollower class.
- **What was acceptable:** having each enemy request its own path from Pathfinder inside Enemy. This doesn't match Player.java, which never pathfinds on its own, but it makes sense: every enemy type chases the player, so they all need the same pathfinding call.
- **Why it matters:** if collision lives inside Enemy, the player and enemies follow two separate copies of the rule, and a fix to one can miss the other.
- **Next step:** re-prompted with an explicit split: Enemy only stores its state and moves, PathFollower follows waypoints, and Game applies collision and contact for every entity.


### Player attack is a homing arrow, not a skillshot (Step 8)
- **Decision:** The player attacks like a League auto-attack. Press the attack key with the cursor on (or within 48 px of) an enemy, and an arrow flies at that enemy and turns toward it every tick until it hits.
  - Attack key: A in MOUSE mode. Space in WASD mode, because A already moves left there.
  - Range: 625 px from the player's center to the target's center, checked only when firing.
  - Cooldown: 1 shot per 1.0 s.
  - Can't shoot while moving: in WASD mode no shot while a move key is held; in MOUSE mode firing stops the click-move first, then shoots.
  - Can't shoot while hidden in a bush.
  - Line of sight: you can only fire if no wall is on the straight line to the target. Once fired, the arrow flies over walls.
  - Arrow speed 650 px/s, faster than every enemy (120-160), so a fired arrow always lands.
  - Arrow art: `assets/PlayerArrow.png` (32x32, points right), drawn at 2x and rotated toward its flight direction. Its hitbox is 8x8 at the tip and does not rotate.
- **Why:**
  - The challenge in this game is movement: staying out of reach while choosing when to stop and shoot. Aiming skillshots on top of that would make it a different game.
  - "Can't shoot while moving" plus a 1 s cooldown makes every shot a decision: each stop to shoot is a moment enemies close in.
  - Requiring line of sight keeps walls useful for both sides: you can break line of sight to escape, but you can't shoot through cover.
  - An 8x8 hitbox that doesn't rotate is simple to check with the existing `Hitbox.overlaps`, and at that size nobody can tell it doesn't rotate.
- **Alternatives considered:**
  - Skillshot aimed at the cursor (the original Step 8 plan): rejected, because missing is about aim, not positioning.
  - Arrows blocked by walls mid-flight: rejected, because a shot could miss after you committed to stopping, which feels unfair with a 1 s cooldown.
  - A as the attack key in both modes: impossible, since A is move left in WASD mode.
  - Ignoring the attack key while moving in MOUSE mode: rejected in favor of stop-and-shoot, which feels like League and still never shoots while moving.
- **Consequences:**
  - Changes the Step 8 plan ("aiming with mouse") and answers the open bush question: the player can't attack from a bush.
  - No health yet: a hit only prints a message and removes the arrow. Damage comes with the health step.
  - If the target dies or disappears before the arrow lands, the arrow is removed.
  - JUnit: cooldown blocks a second shot within 1 s; no shot while hidden, moving, out of range, or without line of sight; the arrow reaches a moving target.
