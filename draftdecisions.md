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
  - Range: 600 px from the player's center to the target's center, checked only when firing (about 19 tiles, a bit under half the map width).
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

---
<!-- Drafted 2026-12-07 from the work done on Dec 5-6. Check every number against the code before moving to DECISIONS.md. -->

### Fullscreen with a scaled map, and the 44 x 24 map (Step 4, supersedes "25 x 17 tiles")
- **Decision:** The window opens maximized with the normal macOS fullscreen button. All game logic stays in map pixels (32 px tiles); only the drawing is scaled: `scale = min(viewW / mapW, viewH / mapH)`, centered, with black bars. The map is drawn once into an image and that image is scaled. Maps are 44 x 24 tiles with a 1-tile black wall border, and no gap between walls is narrower than 2 tiles.
- **Why:**
  - Scaling only the drawing means collision, hitboxes and A* never change when the window size changes.
  - Taking the smaller ratio keeps tiles square instead of stretching them.
  - Drawing each tile with fillRect at a fractional scale left thin seam lines; one pre-drawn image has no seams and is faster.
  - 1-tile gaps technically fit the 24 x 30 hitbox, but a player can't tell that by looking, so every passage is at least 2 tiles wide.
- **Alternatives considered:** A camera that follows the player on a 71 x 47 map (rejected: too big, kiting needs the whole fight on screen). Undecorated fullscreen (rejected: no way to leave fullscreen without a button). Integer-only scaling for sharper pixels (rejected: bigger black bars).
- **Consequences:** Mouse clicks must be converted back: `(screen - offset) / scale`. Every new map must be 44 x 24 with the border and the 2-tile rule.

### A* pathfinding that knows the mover's size (Step 5)
- **Decision:** A* on the tile grid, 8 directions, no diagonal corner cutting, octile heuristic. Tile costs: ground and bush 1, river 2, wall blocked. The version used checks the mover's whole hitbox footprint (`findPath(map, hitbox, goalX, goalY)`), returning pixel waypoints.
- **Why:**
  - River cost 2 matches the player's half speed, so routes avoid water unless the detour is long.
  - No corner cutting keeps a hitbox from clipping a wall corner on a diagonal step.
  - I want enemies with different hitbox sizes. A box bigger than a tile can't fit through a 1-tile gap, so the search has to check the whole footprint.
- **AI issue:** Qwen wrote the footprint version when I asked for a plain tile version. I first replaced it with the simpler version, then put Qwen's back once I decided enemies would have different sizes. It also had for-each loops, which I fixed.
- **Alternatives considered:** BFS (rejected: can't make rivers cost more). Plain 1-tile A* (rejected: wrong for enemies bigger than a tile).
- **Consequences:** Rivers don't slow enemies, but the cost 2 still makes enemies walk around short stretches of water. That's acceptable and gives the player a small edge near rivers.

### Enemies and shared path following (Steps 5-6)
- **Decision:** Two enemy types, Melee (160 px/s, contact damage) and Ranged (120 px/s, shoots ice balls). The player is 250 px/s. Both use a shared `PathFollower` that follows A* waypoints and re-plans every 0.4 s. Enemies spawn on random ground tiles where their hitbox fits, at least 8 tiles from the player. Ice balls are aimed once when fired and do not curve.
- **Why:**
  - Enemies slower than the player is what makes kiting possible: you can always open distance if you move well.
  - One `PathFollower` for the player's click-to-move and every enemy means one copy of the movement logic; a fix applies to all of them.
  - Re-planning every frame snapped movers back to their own tile center. Every 0.4 s is responsive enough.
  - Random spawns make every retry different; the 8-tile rule stops an enemy from hitting you on the first frame.
  - A curving ice ball could never be dodged, which defeats the point of kiting.
- **AI issue:** The first enemy version put all the rules inside `Enemy.java` (see the rejection entry). Later the re-plan counted frames (every 8) instead of seconds, which made movers jitter and turn back while crossing rivers; changed to 0.4 s with `dt`, and waypoints behind the mover are skipped.
- **Consequences:** Enemies can bunch up because they follow nearly the same routes. Not fixed: separating them needs steering behavior, which is out of scope.

### Terrain rules: rivers and bushes (Step 4)
- **Decision:** River: the player moves at half speed while the tile under the player's center is river. Enemies are not slowed. Bush: the player is hidden while the tile under their center is a bush. While hidden, all enemies stop where they are, contact doesn't count as a hit, the player can't attack, and the player is drawn at 50% opacity. When the player leaves the bush, every enemy re-paths to them immediately.
- **Why:**
  - Using the center tile gives one clear answer per frame and a single tile lookup.
  - The speed factor is recomputed every frame instead of changing `baseSpeed`, so there is no "leave the river" code to forget and boosts can't get mixed up with it.
  - Enemies are already slower than the player, so slowing them in water too would make rivers useless for the player.
  - Bushes are a safe zone on purpose. The game has many enemies that all must die to win, so hiding only buys time; you still have to come out and use the terrain.
- **Alternatives considered:** Enemies walk to the player's last-seen position (built, then replaced: it made bushes too weak for how many enemies there are). A cooldown on hiding after leaving a bush (dropped: simpler without it).
- **Consequences:** Arrows already flying still hit. A player could stall forever in a bush, but can't win that way.

### Levels, win and lose (Steps 9 and 11)
- **Decision:** States: TITLE, PLAYING, LEVEL_CLEARED, DEFEAT, VICTORY. Three levels, each a different map with more enemies: level 1 MAP_03 with 4 (2 melee, 2 ranged), level 2 MAP_01 with 7 (2, 5), level 3 MAP_02 with 10 (3, 7). Clear a level by killing every enemy; lose at 0 HP; win after level 3. HP refills at the start of each level. Dying restarts the current level (R); after victory, R restarts at level 1. Death is checked before "level cleared" in the same tick. The game opens on a title screen with the controls.
- **Why:**
  - More enemies and more ranged ones is a clear difficulty curve that reuses everything already built.
  - Restarting from level 1 after every death is too harsh for 3 levels.
  - Loading a level rebuilds everything from scratch, so no arrow, ice ball or path can leak into the next level.
  - Checking death first means a last kill and your own death in the same tick counts as a loss, not a win.
- **Alternatives considered:** Waves on one map (rejected: different maps show more of the terrain mechanics). Carrying HP between levels (rejected: makes level 3 depend on level 2).
- **Consequences:** The title screen is the only tutorial; level 1 has the fewest enemies so it works as the easy introduction. Home screen was built as its own prompt after the level system, on purpose.

### Power boost rules (Steps 12-13)
- **Decision:** A random boost spawns every 5 s on a ground tile and disappears after 5 s if not picked up, so there is always at least 1 power up on the screen. Walk over it to pick it up; you can hold at most 3 (a full hand leaves it on the ground). Keys 1/2/3 use a slot. Flash: teleport up to 128 px toward the cursor, may pass walls, but must land where the hitbox fits, otherwise the boost isn't used. Dash: 192 px toward the cursor over 0.2 s, stops at walls. Ghost: +30% speed for 5 s. Heal: +10 HP (10% of 100), never above max. Rage: +20% arrow damage for 5 s. Using Ghost or Rage again resets its timer instead of stacking. Boosts are cleared on a new level.
- **Why:**
  - Boosts that expire on the ground make the player take risks to grab them, which is the point of the twist.
  - The 3-slot limit stops hoarding and forces using them.
  - Flash and Dash checking the landing spot or collisions keeps the player from ever ending up inside a wall.
  - Multipliers are computed each frame (like the river) instead of changing base values, so effects can't stick around or stack by accident.
- **Process:** Built in 4 prompts (system + Heal, then Ghost + Rage, then Dash, then Flash) so each could be tested and accepted on its own, with Flash last because it has the trickiest wall rules.
- **Consequences:** JUnit covers each effect, the 3-slot cap, ground expiry, and that Flash and Dash never leave the player inside a wall.

---

## Picture sources
<!-- Required by the handout: where each picture came from. No AI-generated pictures are used. -->

| File (assets/) | What it is | Source | License / permission |
|:---|:---|:---|:---|
| MainCharacter.png | Player (idle) | Drawn by me in Piskel | — |
| MainCharacter_walk0-3.png | Player walk cycle, 4 frames | Drawn by me in Piskel, edited from MainCharacter.png | — |
| meleeGhostChaser.png, _0, _1, _2 | Melee enemy + 3 walk frames | Drawn by me in Piskel | — |
| rangedGhostShooter.png, _0, _1 | Ranged enemy + 2 float frames | Drawn by me in Piskel | — |
| PlayerArrow.png | Player arrow | Drawn by me in Piskel | — |
| EnemyIceBall.png | Ranged enemy projectile | Drawn by me in Piskel | — |
| Heal.png, Ghost.png, Rage.png, Dash.png, Flash.png | Boost icons | Drawn by me in Piskel | — |
| Water.png | River tile | "Animated Water Top View Tileset (Starter Pack) v3" by Zro Dfects, https://zrodfects.itch.io — frame 1 of the 4th blue row, scaled 16x16 to 32x32 (not animated) | Free for personal and commercial use, modifying allowed, credit requested; the pack itself may not be redistributed on its own |
| Ground.png | Ground tile | "Tiny Town" 1.1 by Kenney, https://kenney.nl/assets/tiny-town — tile_0001 (grass), scaled 16x16 to 32x32 | CC0 (public domain); credit to Kenney not required but given |
| Wall.png | Wall tile | "Tiny Town" 1.1 by Kenney, https://kenney.nl/assets/tiny-town — tile_0126 (stone brick wall), scaled 16x16 to 32x32 | CC0 (public domain) |
| Bush.png | Bush tile | "Tiny Town" 1.1 by Kenney, https://kenney.nl/assets/tiny-town — tile_0005 (bush) drawn on top of tile_0001 (grass), scaled 16x16 to 32x32 | CC0 (public domain) |

Pictures drawn in code with Graphics2D (no file): HP bars, state banners, title and help screens, boost slot frames.

