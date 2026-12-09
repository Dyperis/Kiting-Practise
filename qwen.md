# Qwen Change Log

> **Maintenance rule:** Every time the user *accepts* changes made by Qwen (the assistant),
> this file must be updated with a new dated entry describing what was changed and why.
> Newest entries go at the top.

Project: **Kiting Trainer** (Java / Swing pixel-art kiting practice game).
Workspace: `/Users/dangminh/Kiting-Practise`

---

## 2026-12-08 — Final polish: pause menu, title screen, restart flow, stage counter

Polish pass over the menus and flow, with **no gameplay numbers, boosts, enemy AI,
Pathfinder/PathFollower or test changes**.

- [`src/Game.java`](src/Game.java): new `GameState.PAUSED` (freezes the whole
  simulation, since `update` only advances in PLAYING); new `togglePause()`
  (Esc flips PLAYING/PAUSED), `restartLevel()` (= `loadLevel(levelIndex)`, only
  while PAUSED) and `restartGame()` (= `loadLevel(0)`, only while PAUSED);
  `onEnterPressed` now also starts a new run (loadLevel(0), which resets HP,
  stage, enemies, arrows, ice balls, ground/held boosts, Ghost/Rage/Dash timers
  and the attack cooldown) from DEFEAT and VICTORY.
- [`src/GamePanel.java`](src/GamePanel.java):
  - Title screen redrawn with measured two-pass layout (no overlap at any size):
    game name, goal line, full control list, "Press Enter to start", plus a
    Graphics2D-drawn rounded **"How to play (H)"** button centered under the
    Enter line (click or H opens an in-panel How-to-play page, closed by
    Esc/H; not a Swing JButton, not shown in PLAYING/PAUSED/DEFEAT/VICTORY).
  - Esc while PLAYING opens a Graphics2D **pause popup** (not a JOptionPane):
    Resume (Esc) / Restart level (L) / Restart game (G) / Quit (Q); every option
    works by its key and by clicking it (screen-coord hit test in
    `mousePressed`). Esc on TITLE still quits; Esc on the How-to page returns
    to the title.
  - DEFEAT banner now reads "You ran out of HP on stage N. / R: retry stage N,
    Enter: new game from stage 1"; VICTORY reads "You cleared all 3 stages! /
    Enter or R: play again from stage 1" (banner box supports multiple lines).
  - New `Stage N / 3` label drawn top-center (screen space) during PLAYING and
    PAUSED, next to the HP bar.
  - The bottom bar now holds ONLY the WASD/MOUSE mode toggle: the Swing
    **Tutorial button and `showTutorial()` dialog were removed**.
- [`CODEMAP.md`](CODEMAP.md): Game row (PAUSED state, pause/restart methods,
  Enter on defeat/victory) and GamePanel row (title content, drawn how-to page,
  pause popup, stage counter, bar reduced to mode buttons only) updated.

Key bindings after this change: Enter (start / new game from DEFEAT & VICTORY),
R (retry stage on DEFEAT / replay from stage 1 on VICTORY), Esc (pause /
resume; quit on TITLE, cleared banner, DEFEAT, VICTORY; close How-to page),
L (restart level from pause), G (restart game from pause), Q (quit from
pause), H (How to play on TITLE), N (skip stage while PLAYING), 1/2/3 (use
boost), WASD + Space (keyboard mode), mouse click + A (MOUSE mode), F
(maximize toggle).

`./build.sh`: compile OK, **67/67 JUnit tests pass** (JUnit covers
Hitbox/GameMap/Pathfinder/PathFollower/Game movement, not the Swing UI).

## 2026-12-08 — Tutorial button on the home screen

Added a **Tutorial** button to the bottom control bar (which is always visible,
including on the TITLE home screen). Clicking it opens a modal, scrollable dialog
showing the how-to-play text verbatim with a single **Close** button. After the
dialog closes, keyboard focus is returned to the game panel so WASD/Space controls
keep working when the game starts. No game rules, sprites, or input handling
changed.

- [`src/GamePanel.java`](src/GamePanel.java): new `tutorialButton` field;
  `buildModeSelector` adds the Tutorial button to the bottom bar; new
  `showTutorial()` builds a non-editable word-wrapping `JTextArea` (the five
  tutorial bullets joined by blank lines) inside a `JScrollPane`, shows it via
  `JOptionPane.showOptionDialog` (Close option), then calls
  `requestFocusInWindow()`. The button's action does not alter the control mode.
- [`CODEMAP.md`](CODEMAP.md): updated the `GamePanel.java` row (Tutorial button +
  `showTutorial`).

`./build.sh`: compile OK, 67/67 JUnit tests still pass. (JUnit only covers
Hitbox/Pathfinder/etc., so the new Swing UI was verified by build + manual
behavior expectations, not tests.)

## 2026-12-08 — N skip-level key for testing/grading

Added a testing/grading shortcut: pressing **N while PLAYING** skips to the next
level the same way a normal clear does, and on the last level goes straight to
VICTORY. N is a no-op in TITLE, LEVEL_CLEARED, DEFEAT and VICTORY. No gameplay,
boost, enemy-AI, Pathfinder or PathFollower behavior changed, and no test files
touched.

- [`src/Game.java`](src/Game.java): new `onNPressed()` mirroring the existing
  `onEnterPressed`/`onRPressed` flow handlers. In `PLAYING`, if
  `levelIndex >= LEVELS.length - 1` it sets `state = VICTORY`; otherwise it calls
  `loadLevel(levelIndex + 1)` (identical to the auto-advance path in `update`).
  Returns immediately in every other state.
- [`src/GamePanel.java`](src/GamePanel.java): `keyPressed` now forwards
  `VK_N` to `game.onNPressed()` (next to the existing ENTER/R wiring), and
  `drawTitle` adds a fifth hint line `"N: skip level (testing)"` (size 20f) under
  the existing control hints.
- [`CODEMAP.md`](CODEMAP.md): updated the `Game.java` row (new `onNPressed`
  method + behavior) and the `GamePanel.java` row (title hint + N forwarding).

`./build.sh`: compile OK, 67/67 JUnit tests still pass.

## 2026-12-08 — JUnit tests for Pathfinder and PathFollower

Added 9 tests to [`src/JUnitTest.java`](src/JUnitTest.java) (23 → 32, all
passing via `./build.sh`). Expected values come from the stated routing rules,
not from reading/observing game behavior; **no game code was changed**. Added
the `java.awt.geom.Point2D`, `java.util.List` and `assertNotEquals` imports the
new tests need.

- **Pathfinder** (7 tests): route goes around a wall block (asserts adjacency of
  consecutive tiles and that no tile lands inside the wall rectangle); start ==
  goal yields a one-tile path; a goal on a wall tile yields an empty path; a
  goal sealed by walls on all 8 sides yields an empty path; no diagonal step
  ever cuts a corner where two walls meet diagonally (both orthogonal side
  tiles must be open); a 48×48 footprint cannot path through a 1-tile gap in a
  wall barrier, while a 24×30 footprint passes the same gap (and ends exactly on
  the goal point).
- **PathFollower** (2 tests): drives a goal around a wall barrier to completion
  (`hasGoal()` clears once arrived, mover within 1 px of the goal); with no goal
  set, `update` never moves the mover. A private `TestMover implements
  PathFollower.Mover` (a public interface, so no production change) supplies the
  mover using the documented moveTowards contract. A `boxAtTileCenter` helper
  builds footprint actors centered on a tile.
- **No non-test code changes:** `PathFollower.Mover`, `hasGoal`, `setGoal` and
  `Pathfinder.findPath` already exposed everything needed.

## 2026-12-08 — JUnit tests for GameMap loading/collision and the river rule

Added 12 tests to [`src/JUnitTest.java`](src/JUnitTest.java) (11 → 23, all
passing via `./build.sh`). Per follow-up feedback the task's originally
suggested separate test classes were merged into `JUnitTest.java`, which is now
the single home for all project tests; the temporary `src/GameMapTest.java` was
created and then removed. Expected values were derived from the stated rules
(44x24 maps, 1-px wall penetration collides, river halves the per-tick move),
not by adjusting tests to match observed behavior; no game code was changed.

- **GameMap.fromText:** MAP_01/02/03 each load as 44 cols x 24 rows; uneven rows
  and unknown tile characters throw `IllegalArgumentException`.
- **getTileAtPixel:** returns null for points outside the map (left/top edges via
  negative coords; right/bottom via exactly `getWidth()`/`getHeight()`).
- **collidesWithSolid:** false on open ground; true when a 24x30 box pokes 1 px
  into a wall tile; false when the box hangs off (or is fully outside) the edge
  of a ground-only map — documenting that off-map cells are not solids.
- **River:** through `Game.update` (headless, no Swing/GamePanel): full base
  distance on ground, half on a RIVER tile, and the river distance equals
  exactly half the ground distance for the same dt. A private helper
  `startGameOn(rows, px, py)` swaps `Game.LEVELS[0]` (a public static final
  array, so slot contents are assignable without touching game code) to install
  a tiny test map with 0 enemies, then starts the game and repositions the
  player via the existing `setPosition`.
- **No non-test code changes:** `Player.setPosition`, `Game.getPlayer`,
  `Game.update`, `Game.onEnterPressed` and the public `Game.LEVELS`/`Level`
  already provided everything needed. Note: `JUnitTest` mutates
  `Game.LEVELS[0]`, which does not affect the real game (separate process) and
  is re-installed by each river test.
- **Docs:** updated the `JUnitTest.java` row in [`CODEMAP.md`](CODEMAP.md).

## 2026-12-08 — Javadoc conversion across all source classes

Converted the comments on every class and every public method/constructor in
`src/` to proper Javadoc (`/** */`) with `@param` for each argument and
`@return` for each non-void result, and standardized each class header to
`@author Dang Phan` plus today's `@version December 8, 2026`. **No code was
changed** — only comments (signatures and bodies were copied verbatim into both
sides of every diff so nothing could drift). Existing class `@version` strings
(December 6 / April 10, 2026) were bumped to December 8, 2026; classes that had
no header (TileType, Player, Boost, Game) gained one. Sprite.java and
PixelSprite.java previously carried `@author Purdue CS` and were set to
`@author Dang Phan` for consistency with the rest of the codebase.
JUnitTest.java was left untouched (project rule). Private helpers, field/inline
comments, and non-public members were intentionally skipped.

- **Files touched:** [`src/Hitbox.java`](src/Hitbox.java),
  [`src/GameMap.java`](src/GameMap.java), [`src/Maps.java`](src/Maps.java),
  [`src/TileType.java`](src/TileType.java), [`src/Player.java`](src/Player.java),
  [`src/Arrow.java`](src/Arrow.java), [`src/IceBall.java`](src/IceBall.java),
  [`src/Boost.java`](src/Boost.java), [`src/Enemy.java`](src/Enemy.java)
  (incl. nested Melee/Ranged), [`src/Pathfinder.java`](src/Pathfinder.java),
  [`src/PathFollower.java`](src/PathFollower.java) (incl. the `Mover` interface),
  [`src/Game.java`](src/Game.java) (incl. ControlMode/GameState enums and Level),
  [`src/GamePanel.java`](src/GamePanel.java), [`src/Main.java`](src/Main.java),
  [`src/Sprite.java`](src/Sprite.java), [`src/PixelSprite.java`](src/PixelSprite.java).
- **Verification:** `./build.sh` → COMPILE_OK, all 11 JUnit tests pass.

## 2026-12-07 — Boost system: Flash teleport boost (+ spawn cadence to 5 s)

Adds a fifth boost type, **Flash**: an instant teleport toward the cursor, up to
128 px (4 tiles); when the cursor is closer than 128 px the player lands exactly
on it. Flash CAN cross walls, but the landing spot must be valid — the player's
hitbox fully inside the map and `map.collidesWithSolid` false. When the target
spot is invalid it is walked back toward the player 4 px at a time and the first
valid spot is used; if no valid spot exists farther than 4 px from the player,
the flash does not happen and the boost is NOT consumed (the early return in
`useBoost` keeps the slot filled). A successful flash cancels any click-to-move
route; bush hiding is rechecked normally on the next tick (no state added to
update()). Icon: `assets/Flash.png`. Per follow-up feedback, the boost spawn
cadence was also changed from 10 s to **5 s** (`BOOST_SPAWN_INTERVAL`).

- **[`src/Boost.java`](src/Boost.java):** `Type` enum now `{HEAL, GHOST, RAGE,
  DASH, FLASH}`; `apply` untouched (only HEAL acts there — Flash teleports the
  player through Game.useBoost, noted in the comment).
- **[`src/Game.java`](src/Game.java):** New constants `FLASH_RANGE=128`,
  `FLASH_STEP=4`, `FLASH_MIN_LAND=4`. `useBoost` gains a FLASH case calling the
  new private `tryFlash(cursorX, cursorY)`: it clamps the player→cursor vector to
  FLASH_RANGE (shorter cursor = exact cursor landing), then steps back 4 px at a
  time checking `isFlashSpotValid()` (hitbox fully in-map AND not overlapping a
  solid tile); first valid spot wins via `player.setPosition`. No valid spot →
  the player is restored and `useBoost` returns WITHOUT emptying the slot. A
  successful flash cancels click-to-move (`hasTarget=false` + fresh
  `playerFollower`), same as Dash. Flash is instant, so update()/tick need no
  changes and `loadLevel` has nothing to reset. `BOOST_SPAWN_INTERVAL` 10.0 → 5.0
  (comment in update() adjusted accordingly).
- **[`src/GamePanel.java`](src/GamePanel.java):** Loads `assets/Flash.png`;
  `boostTexture` maps `FLASH`, so ground FLASH boosts and held slots render the
  icon. No other drawing changes (Flash has no timed HUD label).
- **[`CODEMAP.md`](CODEMAP.md):** Game/Boost/GamePanel rows updated for FLASH
  and the 5 s spawn timer; `tryFlash`/`isFlashSpotValid` listed under Game's
  key methods.

Untouched per the task: Pathfinder, PathFollower, Hitbox, enemy AI, the
scaling code, and all test files.

## 2026-12-07 — Boost system: Dash movement boost

Adds a fourth boost type, **Dash**: on use the player rockets toward the cursor
at 960 px/s for 0.2 s (a 192 px / 6-tile burst). It cannot pass through walls —
every dash step uses the codebase's normal collision rule (save x/y, move, and
if `map.collidesWithSolid` restore, ending the dash early where the player is).
The river does not slow it (it spends real `dt`, not the river-scaled `moveDt`).
While dashing, WASD and click-to-move are ignored and attacking is blocked; a
dash also cancels any pending click-to-move route. If the cursor is on the
player (closer than 1 px) the boost is NOT consumed. Icon: `assets/Dash.png`.

- **[`src/Boost.java`](src/Boost.java):** `Type` enum now `{HEAL, GHOST, RAGE,
  DASH}`. `apply` still only handles HEAL — Dash moves the player through
  Game.useBoost/tickDash (documented in the apply comment).
- **[`src/Game.java`](src/Game.java):** New state `dashTimer` / `dashDirX` /
  `dashDirY` and constants `DASH_SPEED=960`, `DASH_DURATION=0.2`,
  `DASH_MIN_CURSOR_DIST=1`. `useBoost` gains a DASH case: it measures the
  player→cursor vector; if `dist < DASH_MIN_CURSOR_DIST` it returns WITHOUT
  emptying the slot (boost not used up), otherwise it stores the unit direction,
  sets `dashTimer = DASH_DURATION`, and cancels click-to-move (`hasTarget=false`
  + fresh `playerFollower`). `update` runs `tickDash(dt)` as a new first branch
  of the player-movement block (so WASD and the PathFollower are both skipped
  while dashing). `tickDash` advances by `DASH_SPEED * min(dt, dashTimer)` along
  the saved direction with the save/move/restore collision rule (exactly 192 px,
  river-neutral, ends early on a wall). `tryAttack` now returns false while
  `dashTimer > 0`; `setMouseTarget` is ignored while dashing. `loadLevel` zeroes
  the dash. New getter `getDashTimeRemaining()` for the HUD.
- **[`src/GamePanel.java`](src/GamePanel.java):** Loads `assets/Dash.png`;
  `boostTexture` maps `DASH`, so ground DASH boosts and held slots render the
  icon. Dash is a momentary action (no lingering effect), so the HUD effect
  labels (Ghost/Rage only) are unchanged.

Not touched: Pathfinder, PathFollower, Hitbox, enemy AI, the scaling code, or
any test file. `./build.sh` is green (11 tests pass); Dash behavior was verified
via a throwaway harness (distance == 192 px, on-cursor keeps the boost, attack/
WASD/click blocked during a dash, wall blocks early, dash cancels click-to-move).

## 2026-12-07 — Boost system: Ghost and Rage timed effects

Extends the Boost pickup system with two new timed power-ups that spawn
alongside Heal: **Ghost** (player moves 30% faster for 5 s) and **Rage**
(arrows created while active deal 50% more damage for 5 s). The ground spawn
now picks a type uniformly at random from every `Boost.Type` that exists, so
future types spawn for free. Using the same timed boost while it is already
active resets its 5 s timer (no stacking); both timers count down with `dt`
only while PLAYING and are cleared by `loadLevel`.

- **[`src/Boost.java`](src/Boost.java):** `Type` enum now `{HEAL, GHOST, RAGE}`.
  `apply` still only handles HEAL — Ghost/Rage have no player mutation; their
  timers live in Game (documented in the apply comment).
- **[`src/Game.java`](src/Game.java):** New state `ghostTimer` / `rageTimer`
  (seconds left) and constants `BOOST_EFFECT_DURATION=5`,
  `GHOST_SPEED_FACTOR=1.3`, `RAGE_DAMAGE_FACTOR=1.2`. `update` (PLAYING only)
  ticks both timers (clamped at 0) and multiplies the existing speed factor by
  `GHOST_SPEED_FACTOR` while Ghost runs — `baseSpeed` is never touched, and
  this composes with the river 0.5 factor (river + Ghost = 0.65x). `tryAttack`
  bakes damage at arrow creation (`ARROW_DAMAGE * RAGE_DAMAGE_FACTOR` while
  Rage is active), so already-flying arrows keep their damage. `useBoost`
  switches on type: GHOST/RAGE reset their timer to full, everything else goes
  through `Boost.apply` as before. `spawnRandomBoost` picks the type via
  `Boost.Type.values()[rng.nextInt(n)]` instead of hard-coding HEAL.
  `loadLevel` zeroes both timers. New getters `getGhostTimeRemaining()` /
  `getRageTimeRemaining()` for the HUD.
- **[`src/GamePanel.java`](src/GamePanel.java):** Loads `assets/Ghost.png` and
  `assets/Rage.png`; `boostTexture` maps the two new types, so ground boosts
  and held slots render their icons. `drawBoostHud` now lists active effects to
  the right of the slots — icon plus "Ghost 3.2s" / "Rage 4.7s" (one decimal
  via a locale-proof `oneDecimal` helper) — shown only while the timer runs.
- Untouched per task: Pathfinder, PathFollower, Hitbox, enemy AI, the
  scaling/view code, and all test files. `speedUp` was not used.

Verification: `./build.sh` — compile clean, 11/11 existing tests pass.

## 2026-12-07 — Boost pickup system (Heal power-up)

Adds the first Boost power-up, `Heal`, and the boost infrastructure it needs:
random ground spawns on a 10s cadence (reusing the mob-spawn placement rule),
5s expiry on the ground, pickup on hitbox contact into a 3-slot held inventory,
and use via keys 1/2/3 while PLAYING. Game owns the boost list, the held slots,
the spawn timer and `useBoost`; the panel only forwards input and draws.

- **[`src/Boost.java`](src/Boost.java) (new):** One power-up — `Type` enum
  (currently just `HEAL`), center position, a 24x24 `Hitbox`, a `timeRemaining`
  ground-expiry countdown advanced by `tick(dt)`, and `apply(player, cursorX,
  cursorY)`. Heal restores 10% of max HP (never above max) via `player.heal`;
  the cursor args are ignored now but reserved for future aimed boosts.
  `setPosition` recenters the hitbox and exists only for spawn placement.
- **[`src/Player.java`](src/Player.java):** Added `heal(int amount)` that raises
  health clamped at `maxHealth` (mirror of `takeDamage`, throws on negative).
- **[`src/Game.java`](src/Game.java):** Added `boosts` ground list, a
  `heldBoosts[3]` array (slot 0 = key 1), `boostSpawnTimer`, and constants
  `BOOST_SPAWN_INTERVAL=10` / `BOOST_LIFETIME=5`. In `update` (PLAYING only):
  the timer reuses `placeRandomly`'s rule via a new `spawnRandomBoost`
  (random clear GROUND tile, 1000 tries, null-map guarded); each ground boost
  ticks (removed on expiry) and, if its hitbox overlaps the player, moves into
  `firstEmptyBoostSlot` and disappears (stays on ground when all 3 are full).
  New `useBoost(slot, cursorX, cursorY)` does nothing unless PLAYING and the
  slot is filled, applies the effect and empties the slot. `loadLevel` clears
  `boosts`, nulls `heldBoosts`, and resets `boostSpawnTimer`. Getters
  `getBoosts` / `getHeldBoost` for the panel/tests.
- **[`src/GamePanel.java`](src/GamePanel.java):** Loads `assets/Heal.png`
  (32x32, drawn at 1x = one tile). Keys 1/2/3 call `useBoostNow(slot)` which
  maps the cursor to map pixels with the same screen→world transform as
  `attackNow` and invokes `game.useBoost`. New draws: `drawBoosts` (ground
  boosts, in world space, wired into `paintComponent` after ice balls) and
  `drawBoostHud` (three labeled slot boxes under the HP bar, screen space).
  `boostTexture(type)` maps a `Boost.Type` to its image for both.
- **[`CODEMAP.md`](CODEMAP.md):** Added the `Boost.java` row and updated the
  `Game.java` / `GamePanel.java` / `Player.java` ownership + key-method cells.

Scope note: only `Heal` was requested; the remaining boost types are intentionally
not added yet (the `Type` enum, texture switch, and spawn default all leave room
for them). `./build.sh` compiles clean and all 11 JUnit tests still pass (the
suite covers Hitbox/Pathfinder, so it does not exercise the new boost logic).

## 2026-12-07 — Terrain tiles now use real textures instead of flat colors

Replaces the solid-color fill of every map tile with the matching 32x32 texture
already shipped in `assets/` (Ground.png, Wall.png, Water.png, Bush.png), so the
map renders as actual tile art. The change is isolated to the rendering layer:
`Game`, `GameMap`, `Maps`, `TileType`, collision, pathfinding and the test suite
are untouched, and the map's geometry/rules are unchanged.

- **[`src/GamePanel.java`](src/GamePanel.java):** Added four `BufferedImage`
  fields (`groundImage`, `wallImage`, `riverImage`, `bushImage`) loaded once in
  the constructor via `ImageIO.read` (each tolerates a missing file, becoming
  null). Rewrote `drawMap`: the per-cell `switch` now selects the tile's texture
  plus a fallback color, and paints with `g2.drawImage(tex, x, y, tileSize,
  tileSize, null)`; if a texture is null it falls back to the original
  `fillRect` color (water blue, stone gray, dense green, open grass). Because
  `drawMap` is baked into `mapImage` (rebuilt only on `setGameMap`), the textures
  are rasterized once and blitted each frame as before. The textures are 32x32,
  matching `GameMap.getTileSize()`, so there is no scaling seam.
  - Note: the previous WALL branch drew map-border walls black and interior
    walls stone-gray; both now use `Wall.png`. The fallback color used is the
    interior stone-gray, applied uniformly only if `Wall.png` is missing.

## 2026-12-07 — Player + enemy sprite flipbook animation (with horizontal facing)

Adds frame-by-frame sprite animation for the player and both enemy types using the
walk/ghost frames already in `assets/`. Animation is dt-based (a seconds timer, not
a frame counter), every image is read from disk once at construction, and the sprite
mirrors horizontally when the last horizontal move was leftward. Hitbox sizes,
movement, Pathfinder/PathFollower, game states and tests are untouched; the 2x scale,
the 50% alpha while hidden in a bush, and the red debug hitbox all behave as before.

- **[`src/Player.java`](src/Player.java):** Loads the idle frame
  (`MainCharacter.png`) and the four walk frames (`MainCharacter_walk0..3.png`) once
  in the constructor. New `updateAnimation(dt, isMoving, dx)` cycles walk0..3 at
  10 fps while moving, shows idle and resets to walk0 when still, and sets
  left/right facing from the net horizontal displacement `dx`. New `draw(Graphics2D)`
  paints the active frame centered at x/y at 2x, mirrored via an `AffineTransform`
  when facing left. `movePlayer`/`moveTowards` are otherwise unchanged (no facing
  logic added there, so a wall-rollback can't mis-flip).
- **[`src/Enemy.java`](src/Enemy.java):** Replaced the single lazy-loaded image with
  a `frames[]` array read once per type, plus a per-enemy `fps`, `frameTimer`,
  `frameIndex`, `faceLeft`/`moving`. Constructor now takes `String[] framePaths,
  double fps` (and still keeps `spritePath` = frame 0 for `getSpritePath()`).
  `update` measures the follower's net move to set `moving`/`faceLeft`; when the
  player is hidden the enemy is frozen and rests on frame 0. `draw` paints the
  current frame (or frame 0 when still), mirrored when facing left; hitbox and HP
  bar drawing are unchanged. `Melee` uses `meleeGhostChaser_0/_1.png` at ~5 fps;
  `Ranged` uses `rangedGhostShooter_0/_1.png` at ~4 fps.
- **[`src/Game.java`](src/Game.java):** After the player moves each PLAYING tick,
  Game measures its net displacement and calls `player.updateAnimation(dt, moved,
  pdx)`, so animation/facing reflect the actual on-screen move in both WASD and
  MOUSE modes (a wall-blocked move rolls back to idle).
- **[`src/GamePanel.java`](src/GamePanel.java):** Dropped the static
  `PixelSprite`/`playerSprite` field, its per-tick position sync and
  `setPlayerSprite`. The player is now drawn directly via `player.draw(g2)` while
  keeping the existing 50% alpha composite when hidden in a bush. Enemy/arrow/
  ice-ball/hitbox drawing unchanged.
- **[`src/Main.java`](src/Main.java):** No longer constructs/registers the player
  `PixelSprite` (the player draws itself now).

Note: `PixelSprite.java`/`Sprite.java` are now unused by the player but left in
place (harmless; not part of this change's scope). Kept to indexed loops, no
javadoc. `javac -d out -cp lib/...` -> COMPILE_OK and `./build.sh` -> COMPILE_OK,
11/11 JUnit tests pass.

## 2026-12-07 — Home screen (TITLE state), replaces START

The game now opens on a title/home screen instead of a frozen level. Added
`GameState.TITLE`; the run starts there with the world not yet built, and Enter
loads level 1 fresh. This supersedes the earlier `START` state.

- **[`src/Game.java`](src/Game.java):** `GameState` renamed `START` -> `TITLE`.
  `Game(Player)` no longer pre-loads level 0; it just parks in `TITLE`.
  `onEnterPressed` now calls `loadLevel(0)` (builds the world + roster, enters
  PLAYING). `update` still freezes on every non-PLAYING state (TITLE included).
- **[`src/GamePanel.java`](src/GamePanel.java):** `paintComponent` short-circuits
  to a new `drawTitle` while in TITLE (black background + menu only, no world
  transform/sprites/HUD). `drawTitle` renders in screen space via one indexed
  loop: game name and "Press Enter to start" centered, with the control hints
  ("WASD or mouse to move", "A / Space to attack") underneath. `stateMessage`
  drops its START case (the title is no longer a single-line banner).
- **[`src/Main.java`](src/Main.java):** comment updated (opens on TITLE).

Notes: Escape already quits from every state, so it works on the title screen
unchanged. Kept to indexed loops, no javadoc; did not touch tests or the
AI/pathfinding. `./build.sh` -> COMPILE_OK, 11/11 JUnit tests pass.

## 2026-12-07 — Levels + win/lose flow (START / PLAYING / LEVEL_CLEARED / DEFEAT / VICTORY)

Adds a 3-level campaign with win/lose handling. Each level is a different map with
more enemies; a level is cleared by killing every enemy, you lose at 0 HP, and you win
after the last level. Game becomes the owner of the level progression and a small
state machine; the panel only renders and forwards Enter/R.

- **[`src/Game.java`](src/Game.java):**
  - New `GameState` enum (`START, PLAYING, LEVEL_CLEARED, DEFEAT, VICTORY`) and a
    nested `Level` record `{ map, enemyCount, meleeCount }`. A static `LEVELS` table:
    L1 = `MAP_03`/4 (2 melee,2 ranged), L2 = `MAP_01`/7 (2 melee,5 ranged),
    L3 = `MAP_02`/10 (3 melee,7 ranged) — more ranged in later levels.
  - `Game(Player)` now replaces the old `(Player)` / `(Player,GameMap)` ctors: it calls
    `loadLevel(0)` then parks in `START`. `loadLevel(i)` rebuilds everything from
    scratch — swaps the map, puts the player at the map center with HP refilled,
    clears arrows/ice-balls/click-path, and spawns the roster via a ported
    `placeRandomly` (ground tile, hitbox clear, 8+ tiles from the player).
  - `update` gate: LEVEL_CLEARED counts down `LEVEL_CLEAR_DELAY` (2 s) then auto-loads
    the next level; START/DEFEAT/VICTORY return early (no movement/attacks/enemy AI,
    but the panel keeps painting). After a PLAYING tick: death checked FIRST -> DEFEAT,
    else empty enemies -> LEVEL_CLEARED or VICTORY on the last level.
  - `tryAttack`/`setMouseTarget` guard on PLAYING. `onEnterPressed` (START->PLAYING)
    and `onRPressed` (DEFEAT re-loads current level, VICTORY re-loads level 1). New
    `getMap/getState/getLevelNumber` accessors; `playerFollower` is now non-final so a
    fresh one replaces it each load (PathFollower has no clear method).
- **[`src/Player.java`](src/Player.java):** added `refillHealth()` (health = maxHealth),
  called at every level (re)start.
- **[`src/GamePanel.java`](src/GamePanel.java):** KeyListener forwards Enter->
  `onEnterPressed` and R->`onRPressed`. `paintComponent` mirrors `game.getMap()` and
  rebakes the cached map image via `setGameMap` when it changes (so the panel tracks
  level swaps with no explicit wiring). New `drawStateOverlay`/`stateMessage` paint the
  centered banner in screen space ("Press ENTER to start", "Level N cleared",
  "Defeat - press R to retry", "Victory! - press R to play again"); no overlay while PLAYING.
- **[`src/Main.java`](src/Main.java):** drops the manual map/enemy setup and
  `placeRandomly`; now just `new Player(0,0)` + `new Game(player)` (Game owns levels).

Notes: user spec said "MAP_1"; the real constant is `Maps.MAP_01`. Did not touch
Pathfinder/PathFollower/Hitbox, the scaling code, enemy AI, or any test file.
`./build.sh` -> COMPILE_OK, 11/11 JUnit tests pass.

## 2026-12-06 — Health system (player + enemies), contact/ball damage, HP bars

Adds a real health model so the game can kill things, plus ranged enemy fire and
HP readouts. **Game is the single authority that decides WHEN damage is dealt**;
entities only store/expose health and a `takeDamage`.

- **[`src/Enemy.java`](src/Enemy.java):** base `Enemy` gains `health`/`maxHealth`
  (int), `attackDamage`, and an `attackCooldown`/`attackCooldownDuration` pair
  ticked in `update` (so a frozen/hidden enemy still comes off cooldown).
  Constructors now take `(…, maxHealth, attackDamage, attackCooldownDuration)`.
  New `getHealth/getMaxHealth/getAttackDamage/isDead/attackReady/startAttack` and
  `takeDamage(double)` (clamped at 0, rejects negatives). `Melee`: HP 30, dmg 10,
  0.75 s cooldown. `Ranged`: HP 20, dmg 6, 3 s cooldown, `SHOOT_RANGE = 500`,
  `ICE_BALL_SPEED = 420`. `draw` now paints a small HP bar above each enemy's
  head (`drawHealthBar`, world-space red fill on a dark backing).
- **[`src/Player.java`](src/Player.java):** `health`/`maxHealth` (starts 100),
  `getHealth/getMaxHealth/isDead`, and `takeDamage(double)` (clamped at 0).
- **[`src/Arrow.java`](src/Arrow.java):** now carries `damage` (new 5-arg ctor;
  old 4-arg ctor kept, defaults to `DEFAULT_DAMAGE = 10`). `getDamage()` added.
- **New [`src/IceBall.java`](src/IceBall.java):** enemy-side projectile aimed at
  the `Player`. Route is planned ONCE at throw time with `Pathfinder.findPath`
  (same A* the rest of the game uses; **Pathfinder/PathFollower unchanged**) and
  then **never recomputed** — it walks a frozen waypoint list, so a player who
  moves after the throw makes it fly to where they *were* and miss. Carries
  `damage`; `update(dt)` steps along waypoints, `hasHit()` tests overlap with the
  player's current hitbox, `shouldExpire()` fires when the route finishes or after
  a `MAX_LIFE`. Falls back to a straight line when there is no map.
- **[`src/Game.java`](src/Game.java):** owns `List<IceBall> iceBalls`
  (`getIceBalls()`). `update` now: melee contact damages the player only when
  that enemy `attackReady()` (then `startAttack()`), so a sustained touch drains
  health on a cadence not per-frame; ranged `Ranged` enemies throw an `IceBall`
  every 3 s when the player is within `SHOOT_RANGE` with clear LOS; arrow hits
  call `target.takeDamage(arrow.getDamage())`; dead enemies are pruned with
  `enemies.removeIf(Enemy::isDead)`; ice-balls retire on a player hit, when the
  player is dead, or when the (frozen) route finishes/expires. Both contact and
  new throws are suppressed while the player is hidden in a bush.
- **[`src/GamePanel.java`](src/GamePanel.java):** loads `assets/EnemyIceBall.png`
  and draws in-flight balls (`drawIceBalls`, world-space, 2×). Player HP HUD is
  painted in SCREEN space after the world transform is restored
  (`drawPlayerHealthHud`, top-left 200×20 bar, green→red fill + "HP x / y" label,
  fixed size regardless of map scaling).

**Build/test:** `./build.sh` — compiles all of `src/` (incl. `IceBall.java`) and
runs the suite: 11/11 green. (JUnit only covers Hitbox/Pathfinder, so the new
game logic is verified by compile + reasoning, not yet by unit tests.)

## 2026-12-06 — Homing-arrow auto-attack + build/test routine

Two related changes: the player's ranged attack, and a reusable
`build.sh` so the test file is always part of every compile.

**Feature — homing arrow auto-attack (League style).** The player fires one
arrow that locks onto an enemy and follows it until contact.

- **New [`src/Arrow.java`](src/Arrow.java):** holds `x`, `y`, `speed`, the
  locked `Enemy target`, and an 8×8 [`Hitbox`](src/Hitbox.java) centered on the
  arrow's tip (`(x,y)` IS the tip). `update(dt)` re-aims at the target's *current*
  center each tick, then steps `speed*dt` toward it (clamped to remaining
  distance so a fast frame can't overshoot). `hasHit()` is the tip box overlapping
  the target's hitbox. Pure logic, no Swing — testable headless.
- **[`src/Game.java`](src/Game.java):** owns `List<Arrow> arrows`, an
  `attackCooldown` timer (ticked in `update`), the remembered WASD input
  (`lastXChange/lastYChange`, captured in `update`), and tuning constants
  (cooldown 1.0 s, arrow speed 650 px/s, range 600 px, cursor pickup 48 px, LOS
  sample step 8 px). New `getArrows()`. New `tryAttack(cursorX, cursorY)`
  applies, in order: cooldown elapsed → not moving (WASD: a move key held; MOUSE:
  just stop then shoot) → not hidden → a target at/near the cursor → within range
  → clear line of sight; on success arms the cooldown and spawns an arrow from the
  player center. `pickTarget` = enemy whose hitbox contains the cursor, else
  closest enemy center within 48 px (null otherwise). `hasLineOfSight` samples
  the player→target segment every ~8 px with `GameMap.getTileAtPixel`, blocked by
  any `WALL` (null map = always clear). `update` now advances every arrow and
  removes ones whose target left the enemy list or that hit (printing
  `enemy hit`). No damage yet; nothing else removed.
- **[`src/GamePanel.java`](src/GamePanel.java):** loads `assets/PlayerArrow.png`
  once; a `MouseMotionListener` tracks the last cursor screen position; the attack
  key — **A in MOUSE mode, Space in WASD** (A moves left there) — converts that
  position to map pixels with the same `(px - offset)/scale` undo the click-move
  handler uses and calls `game.tryAttack`. `drawArrows` paints each arrow at 2×
  inside the existing scaled transform, rotated by `atan2(dy,dx)` around the
  arrow's own center (translate→rotate→draw offset by half size) so the right-pointing
  sprite tip always leads.
- Untouched, per spec: Pathfinder, PathFollower, Hitbox, GameMap, Maps, the
  scale-to-fit view code, enemy movement, all test files.

**Process — `build.sh` (+ `.clinerules` rule).** This is a plain `javac` project
whose JUnit 5 suite (`src/JUnitTest.java`) lives in the same `src/` folder and
needs `lib/junit-platform-console-standalone-6.1.3.jar` on the classpath. I had
been compiling with `javac src/*.java` minus the test, which silently drops the
test file (its `org.junit` imports always fail without that jar). `build.sh`
compiles **all** `src/*.java` against the lib jar then runs the suite; `./build.sh
compile` is compile-only. Verified: compiles clean and **11/11 tests pass**.
Registered in `.clinerules` so the test file is part of every future build.

## 2026-12-06 — Enemies stop while the player is hidden (manual change, not by Qwen)

This change was made outside Qwen (by me, with Claude's help). It replaces the
"last-seen" behavior from the Bush stealth entry below.

- **Why:** bushes are meant to be a safe zone. The game will have many more
  enemies that all have to be killed to win, so the player has to use the
  terrain instead of just hiding. Enemies walking to the last-seen spot made
  bushes much weaker than intended.
- **`src/Enemy.java`** — `update(map, player, hidden, dt)` returns immediately
  while `hidden` is true: no new target, no movement. The old route is kept.
- **`src/Game.java`** — removed `lastSeenX`/`lastSeenY`, `lastSeenTarget()`, and
  the re-path to the last-seen spot when the player hides. Kept the immediate
  re-path to the player when they leave the bush. The two for-each loops over
  `enemies` in `update` are now indexed loops.
- Unchanged: hidden = the tile under the player's center is BUSH; no contact
  hits while hidden; the player sprite is drawn at 50% alpha while hidden.

## 2026-12-06 — Bush stealth: BUSH tiles hide the player; enemies converge on last-seen

Feature: a player standing on a `TileType.BUSH` tile is hidden from enemies. When
the player vanishes, every enemy immediately re-paths to where it last saw the
player, walks there, then stops and waits (no wandering). Touching a hidden
player does not register as a hit, and the player sprite is drawn at 50% alpha
while concealed so the mechanic is visible.

Rules implemented (per spec):
- **Hidden test:** the single tile under the player's CENTER is `BUSH`, computed
  fresh every tick (no timer/hysteresis) via [`Game.isHidden()`](src/Game.java:92).
- **Last-seen:** while NOT hidden, `Game` saves `lastSeenX/lastSeenY` = player
  center every tick. If the saved tile is ever a `BUSH`, enemies aim at the center
  of the nearest walkable, non-bush tile among the 8 neighbors
  ([`Game.lastSeenTarget()`](src/Game.java:108)).
- **Immediate repath:** visible→hidden makes every enemy `repathTo(lastSeen)`
  right away (bypassing the 0.4s / `RECOMPUTE_INTERVAL` cadence); hidden→visible
  makes every enemy `repathTo(player)` right away, then the normal cadence resumes.
- **While hidden:** enemy path target stays `lastSeen`; on reaching the route's end
  the follower's goal clears and the enemy waits (empty `PathFollower` path).
- **No hits while hidden:** the `touched` overlap check is gated on `!hidden`.

Changes:
- [`src/GameMap.java`](src/GameMap.java): added `getTileAtPixel(px, py)` — the
  `TileType` for a world-pixel point (null when off-map), the primitive `isHidden`
  builds on.
- [`src/Game.java`](src/Game.java): added fields `lastSeenX/lastSeenY`,
  `wasHidden`, `hidden`; methods `isHidden()`, `isPlayerHidden()` and the private
  `lastSeenTarget()`; constructors seed `lastSeen` to the player's start; `update`
  now computes `hidden`, refreshes `lastSeen`, fires immediate repaths on both
  transitions, passes `hidden` into `Enemy.update`, and suppresses `touched` while
  hidden.
- [`src/Enemy.java`](src/Enemy.java): `update(...)` gained a `hidden` flag — when
  hidden it skips `setTarget` so the existing last-seen route is walked to its end
  and then the enemy holds; added `repathTo(x, y)` to force an instant re-plan via
  `PathFollower.setGoal`.
- [`src/GamePanel.java`](src/GamePanel.java): while `game.isPlayerHidden()`, the
  player `PixelSprite` is painted under `AlphaComposite` 0.5 (other sprites and
  enemies stay fully opaque).

Verified with `javac` across all `src/*.java` (excluding the JUnit test), exit 0.

---

## 2026-12-06 — Fixed broken enemy path following (no chase + stuck on water/walls)

Bug report: "Path following is fully broken. On water tiles the sprite will get
stuck. enemy is not chasing player at all." Diagnosed empirically with headless
harnesses and fixed three root causes in [`src/PathFollower.java`](src/PathFollower.java)
and [`src/Enemy.java`](src/Enemy.java). No game/feature behavior changed beyond
the chase correctness.

1. **Enemies weren't chasing (frozen oscillation).** `Enemy.update` called
   `follower.setGoal()` every tick, which reset the recompute cooldown to `0` and
   forced A* to re-plan every frame. Each re-plan re-anchored the first waypoint
   to the enemy's *own current tile center*, pulling it backward (traced as
   `49.81 ↔ 48.00`) instead of advancing.
   - Fix: added `setTarget(x,y)` that refreshes the goal coordinates **without**
     resetting the cooldown, so the follower re-paths on its cadence and commits
     to a forward route. `Enemy` now calls `setTarget` (not `setGoal`). Tightened
     `RECOMPUTE_INTERVAL` from 15 → 8 so chasers stay responsive.

2. **Stuck on water tiles.** The freshly planned route's first waypoint is the
   aligned anchor of the mover's own tile, which can sit a few pixels *behind* an
   off-center mover; chasing it made the enemy keep snapping back to the current
   river tile instead of crossing.
   - Fix: added `pruneLeadingWaypoints()` (`BACKWARD_PRUNE = 20px` ≈ half a tile)
     to skip leading waypoints that are at/behind the mover, so it always heads
     for a point genuinely ahead. The final goal waypoint is never pruned.

3. **Freezes on wall corners / river edges.** Tile-based A* reserves only
   whole-tile footprints, but a 24×30 pixel hitbox pokes into a neighbouring wall
   tile when off-center. The naive "step then undo the whole step on collision"
   looped forever (move → collide → restore → repeat).
   - Fix: rewrote `step()` to use **axis-separated sliding** via `slideAxis()` —
     on a collision it restores, then retries X and Y independently so the actor
     slides along walls; it advances the waypoint when arrived (`ARRIVE_EPS = 0.6`)
     or fully boxed (both axes blocked), letting the next recompute reroute
     instead of grinding in place.

Verified: `javac` clean on all sources; all **11 `JUnitTest` cases pass** (no test
changed). Headless harnesses confirmed Melee reaches an idle player and crosses
water, the Player MOUSE click-to-move still arrives, Ranged holds its 100–180 band,
and an 8-enemy mix runs without crashes.

---

## 2026-12-06 — Enemy classes (Melee + Ranged) that A*-chase the player

Added hostile enemies that use the **same A\* pathfinding** as the mouse-controlled
player to chase the player, plus a shared follower so the path-following +
collision logic isn't duplicated. Sprites are loaded from `assets/` and every
enemy draws a **red hitbox outline**. `Game` is the single owner of the live
enemy list and runs the enemy-touches-player check.

- **`src/PathFollower.java`** (NEW) — Shared chase brain with a nested `Mover`
  interface (`getX/getY/getHitbox/moveTowards/setPosition`). Plans a
  footprint-aware A\* route via `Pathfinder.findPath`, recomputes on a 15-frame
  cooldown, and follows it one waypoint at a time. Owns the **save → move →
  restore** collision rule: snapshot the position, step toward the waypoint, and
  restore it if the mover's hitbox now overlaps a solid tile. Null map falls back
  to a straight-line goal.
- **`src/Enemy.java`** (NEW) — Abstract base implementing `PathFollower.Mover`
  (so it can be driven by the follower). Holds x/y/baseSpeed/hitbox, loads its
  PNG lazily, and exposes `update(map, player, dt)` that asks the subclass for a
  chase goal then advances via a `PathFollower`. `draw` paints the sprite at 2×
  plus a red hitbox rectangle. Two nested subclasses: `Melee` (paths straight to
  the player) and `Ranged` (keeps a standoff band — approaches when too far,
  retreats when inside `retreatRange`, holds in between). Sprites:
  `assets/meleeGhostChaser.png`, `assets/rangedGhostShooter.png`.
- **`src/Game.java`** — Now owns `List<Enemy> enemies` (`addEnemy`/`getEnemies`)
  and a `touched` flag (`isTouched`). Each `update` advances every enemy and
  records contact via `player.getHitbox().overlaps(enemy.getHitbox())`. Player
  MOUSE-mode steering delegates to a `PathFollower` (replacing the inline
  path/waypoint code) so the player and enemies share one follower.
- **`src/Player.java`** — Implements `PathFollower.Mover`: `getX/getY` now return
  `double`, added `setPosition(x,y)` for exact rollback. Behavior unchanged.
- **`src/GamePanel.java`** — `paintComponent` loops `game.getEnemies()` and calls
  `enemy.draw(g2)` inside the world-space transform (sprite + red hitbox).
- **`src/Main.java`** — Spawns one `Enemy.Melee` and one `Enemy.Ranged` via
  `game.addEnemy(...)` so the chase is observable on start.

Tests: `javac` clean on all sources; all 11 `JUnitTest` cases still pass
(no test changed).


Made the game open maximized and scale the entire map to fit any window size, so
the map can be larger than the old 800x600 window without scrolling. Game logic
stays in map pixels (32 px tiles); **only the drawing is scaled**. [`src/Main.java`](src/Main.java:1)
and [`src/GamePanel.java`](src/GamePanel.java:1) changed; `Pathfinder`, `Hitbox`,
`GameMap`, `Maps`, `Player`, and all tests are untouched.

- **`src/Main.java`** — Normal decorated macOS window (green traffic-light
  fullscreen button intact) that opens maximized. Dropped the earlier
  `setUndecorated(true)` and `frame.setSize(800, 600)`; kept
  `frame.setExtendedState(JFrame.MAXIMIZED_BOTH)` and added
  `frame.setMinimumSize(new Dimension(640, 400))` so it can't shrink to nothing.
  Dropped `setLocationRelativeTo(null)` (fights the maximize). Already loaded
  `Maps.MAP_03`.

- **`src/GamePanel.java`** — Scale-to-fit view + pre-rendered map.
  - New fields `double scale`, `offsetX`, `offsetY` (scale defaults to `1.0` so
    a click before the first paint can't divide by zero), plus a
    `BufferedImage mapImage`.
  - New `updateView(viewW, viewH)`: `viewW = getWidth()`, `viewH = getHeight()`
    minus the bottom WASD/MOUSE bar height; `scale = min(viewW/mapW, viewH/mapH)`;
    `offsetX/Y` center the scaled map. Guards null/empty map by leaving the
    identity transform.
  - `setGameMap` now bakes the map once via `rebuildMapImage()`, which runs the
    existing `drawMap` into a `TYPE_INT_RGB` image at scale 1. This removes the
    hairline seams that appeared from many fractional-scaled `fillRect`s abutting.
    Rebuilt only when the map changes, not every frame.
  - `paintComponent` fills black, sets `KEY_INTERPOLATION = NEAREST_NEIGHBOR`,
    saves the `AffineTransform`, applies `translate(offsetX, offsetY)` +
    `scale(scale, scale)`, then blits `g2.drawImage(mapImage, 0, 0, null)` and
    paints sprites / `drawMouseGuide` / `drawDebugHitbox` on top, then restores
    the saved transform (Swing's SOUTH bar is unaffected). Sprite loop is indexed.
  - Mouse click converts screen→world with `(e.getX() - offsetX) / scale` and
    `(e.getY() - offsetY) / scale` before `setMouseTarget` (unchanged from prior).
  - `drawMap` (now feeding the cached image) paints `WALL` tiles on the map border
    (row 0, last row, col 0, last col) in black; interior walls stay stone gray.
  - Keys: Esc calls `System.exit(0)`; F calls `toggleMaximized()`, which flips the
    ancestor `JFrame` between `Frame.NORMAL` and `Frame.MAXIMIZED_BOTH` (the
    scale-to-fit view recomputes on the next paint).
  - `PixelSprite.draw` ignores its `frameW`/`frameH` args (no clamp/clip), so the
    scaled/translated world coords are fine with no change.

Compiled cleanly with `javac -d out -cp lib/junit-platform-console-standalone.jar src/*.java` (EXIT=0).

---

## 2026-12-05 — Wired the existing A* into mouse (click-to-move) control

The MOUSE control scheme previously drove the player in a straight line toward
the clicked point (`player.moveTowards(targetX, targetY, dt)`), stopping on
contact with walls. The A* pathfinder in [`src/Pathfinder.java`](src/Pathfinder.java:1)
already had a footprint-aware, pixel/`Hitbox` API that returns an ordered list of
world-pixel waypoints; this change makes the MOUSE scheme actually use it so the
player routes *around* solid tiles to reach the click. No new pathfinding, no new
control scheme, no new rendering — only [`src/Game.java`](src/Game.java:1) changed.

- **`src/Game.java`** — Replace the straight-line mouse follow with waypoint
  following over a precomputed A* path.

  - Added `import java.awt.geom.Point2D;`, `java.util.ArrayList`, `java.util.List`.
  - New fields `List<Point2D.Double> path` and `int pathIndex` hold the waypoints
    to follow toward the final clicked destination (`targetX`/`targetY`, still used
    by `drawMouseGuide` for the guide line).
  - `setMouseTarget(x, y)` now calls `recomputePath()` after recording the target.
  - `recomputePath()` (private): calls
    `Pathfinder.findPath(map, player.getHitbox(), targetX, targetY)` and stores
    entries `1..n` (index 0 is the player's current center, per the Pathfinder
    contract). An empty route → `hasTarget = false` (unreachable). When `map == null`
    there is nothing to search, so it falls back to a straight line (`[target]`).
  - `update(...)` MOUSE branch now heads for `path.get(pathIndex)` each tick and
    advances `pathIndex` only when that waypoint is reached (and not blocked by the
    existing wall-rollback guard); clears `hasTarget` when the last waypoint is done.
    WASD branch and terrain/speed logic are unchanged.

  Compiled the gameplay sources (excluding `JUnitTest.java`, whose failures are the
  pre-existing missing JUnit library on the classpath); all gameplay classes build
  cleanly with `EXIT=0`.

---

## 2026-12-05 — A* pathfinding on the tile grid

Added a standalone A* pathfinder over the `GameMap` tile grid so enemies can
plan routes without being implemented yet. The user subsequently expanded it
(derived from a research-paper reference) into a multi-tile, footprint-aware
pathfinder with both a tile-coordinate API and a pixel/`Hitbox` API. This entry
documents the **current** contents of [`src/Pathfinder.java`](src/Pathfinder.java:1);
do not assume the older 1x1-only shape.

- **`src/Pathfinder.java`** (new) — Self-contained class, no gameplay/entity
  code touched.

  Public surface:

  - `public static double tileCost(TileType t)` — single source of terrain cost:
    GROUND 1, BUSH 1, RIVER 2, WALL `+infinity`.

  - `public static List<int[]> findPath(GameMap, startRow, startCol, goalRow,
    goalCol)` — tile-coordinate API. Returns the path start → goal (both
    endpoints included) as `{row, col}` arrays on a **1×1** tile basis. Single
    `[start]` when start == goal; **empty list** (never null) when either
    endpoint is out of bounds / a `WALL`, or when the goal is unreachable.

  - `public static List<Point2D.Double> findPath(GameMap, Hitbox actor,
    double goalX, double goalY)` — pixel/`Hitbox` API for a moving actor with a
    rectangular footprint. Returns world-pixel centers to follow in order
    (start at index 1; index 0 is the actor's current center, included for
    convenience). The footprint's row/col spans are derived from the actor's
    width/height divided by `GameMap.getTileSize()`; the actor's current center
    and `(goalX, goalY)` are snapped to the nearest "anchor" tile via
    `nearestAnchor(...)`, so any multi-tile actor's aligned footprint always
    contains the box's real location. If the start or goal footprint already
    overlaps the map edge, or either footprint is not `fitsOnMap`, or the goal
    is unreachable, an empty list is returned (never null). When the tile
    search collapses to a single tile AND the straight segment between the
    actor's box and the goal box is clear (`clearBetweenBoxes`), the returned
    list is `[current, goal]`; otherwise every tile in the path is emitted as a
    waypoint via `addWaypoint` (which skips duplicates) at the box-centered
    pixel `(col + colsWide/2) * tileSize, (row + rowsTall/2) * tileSize`, then
    the goal pixel is appended.

  Internals:

  - 8-connected grid; straight step cost 1, diagonal `sqrt(2)`, **no corner
    cutting** — a diagonal is rejected unless both orthogonal "side" footprints
    also satisfy `canStandAt` (which checks the whole footprint rectangle via
    `clearTiles`). Entering a footprint costs `step * tileCost(terrain under
    footprint center)`.
  - Octile heuristic `(dx+dy)+(sqrt(2)-2)*min(dx,dy)`; `PriorityQueue` ordered
    on `f = g + h`; `gCost[][]` seeded to `+infinity`; `closed[][]` set (popped
    nodes already closed are skipped); flat `cameFrom` indexed by `row*cols+col`
    that rebuilds the path from the goal then `Collections.reverse`-es it.
  - Directions live in parallel `dRow`/`dCol` arrays.
  - Helper methods to be aware of: `nearestAnchor`, `addWaypoint`, `fitsOnMap`,
    `clearBetweenBoxes`, `clearTiles`, `canStandAt`, and the internal
    `findTilePath(map, sr, sc, gr, gc, rowsTall, colsWide)` — the tile
    `findPath` overload simply forwards with `(1, 1)` spans.
  - Loop style note: a couple of loops currently use for-each (e.g.
    `for (double[] row : gCost)` and `for (int[] tile : tiles)`); the rest are
    indexed.

**Build status:** compiles cleanly against `GameMap`/`TileType`/`Hitbox`.

---

## 2026-12-05 — River slows the player to half speed

Added terrain speed: standing in a `RIVER` tile halves the player's effective
speed, with **no change to `baseSpeed`** (it stays reserved for `speedUp()`
power boosts). Implemented entirely in `Game`; `Player` is untouched.

- **`src/Game.java`** — At the top of `update(...)`, each frame picks a terrain
  `factor` from the SINGLE tile under the player's CENTER
  (`getTile((int)floor(y/TILE), (int)floor(x/TILE))`): `RIVER → 0.5`, anything
  else → `1.0`. The per-frame step is then scaled by passing `moveDt = dt *
  factor` into the existing `movePlayer`/`moveTowards` calls, so effective speed
  = `baseSpeed * factor` while `baseSpeed` is never mutated. Because the factor
  is recomputed every frame, full speed returns automatically once the player is
  off the river — there is no "leave river" code. The wall-collision reversal
  reuses the same `moveDt`, so a blocked move still cancels exactly.
  Bounds-guarded via `map.inBounds`; out-of-map / no-map defaults to `1.0`.

**Build status:** full `javac` (incl. JUnit) compiles cleanly and `JUnitTest`
passes 11/11.

---

## 2026-12-05 — Player ↔ WALL collision (Game owns the rule)

Added tile collision so the player can't move into or through WALL tiles. The
collision *rule* lives in `Game`; `Player` keeps doing its own movement
(unchanged), and `Game` rolls back any move that ends inside a wall.

- **`src/TileType.java`** — Added `isSolid()`: true only for `WALL`
  (`RIVER`/`GROUND`/`BUSH` stay walkable). This is the "wall blocks passing"
  feature requested.

- **`src/GameMap.java`** — Added `getTileHitbox(row, col)` (a `TILE_SIZE`×
  `TILE_SIZE` box covering one cell) and `collidesWithSolid(Hitbox)` which
  reports whether a box overlaps any solid tile, using each wall tile's hitbox
  and the existing `Hitbox.overlaps`.

- **`src/Game.java`** — Added a `GameMap map` field and a `Game(player, map)`
  constructor. In `update(...)`, after the player moves, if
  `map.collidesWithSolid(player.getHitbox())` the move is undone (reverse the
  WASD step, or step back to the pre-move point in MOUSE mode), so the player
  stops at walls instead of entering/passing them. No new helper functions.

- **`src/Player.java`** — Left exactly as before (movement and hitbox update
  stay here); collision is not the player's responsibility.

- **`src/Main.java`** — Switched to `new Game(player, map)` so the world is
  wired into the collision rule. (The active map was changed to `MAP_02` by
  the user, not in this edit.)

**Build status:** full `javac` (incl. JUnit) compiles cleanly and
`JUnitTest` passes 11/11.

---

## 2026-12-05 — Text-loaded maps + first map + center spawn

Made the game load maps written as text and start on the first one. Changes:

- **`src/GameMap.java`** — Added static factory `fromText(String[] rows)`:
  each String is one row and each character is one tile (`'.'` = GROUND,
  `'#'` = WALL, `'~'` = RIVER, `'B'` = BUSH, via a private `charToTile`
  helper). Rows must all be the same length or an
  `IllegalArgumentException` is thrown; unknown characters also throw.
  Existing constructors and accessors untouched.

- **`src/Maps.java`** (new) — Holds the maps as text. `MAP_01` is the
  first map (6 rows × 10 cols: a wall block, a river strip, and two
  bush pairs) exactly as specified.

- **`src/Main.java`** — Builds the world with
  `GameMap.fromText(Maps.MAP_01)`, spawns the Player at the map's
  center (`map.getWidth() / 2.0, map.getHeight() / 2.0` → pixel 160, 96
  for this map), and passes the map to the panel via the existing
  `panel.setGameMap(map)` so the terrain renders behind the sprites.

Nothing else changed. **Build status:** `javac -d out` on all main
sources compiles cleanly; `JUnitTest.java` also compiles when run with
`-cp lib/junit-platform-console-standalone-6.1.3.jar`.

---

## 2026-12-04 — Hitbox primitive + Player collision box + debug overlay

Added an axis-aligned collision primitive and wired it to the player. Changes:

- **`src/Hitbox.java`** (new) — AABB described by center (`centerX/centerY`)
  and full size (`width/height`). Exposes `left/right/top/bottom` derived from
  center ± half-extents, `overlaps(Hitbox)` using **strict** inequalities so
  boxes that merely touch on an edge or corner do NOT overlap, and tile-coverage
  helpers `firstCol/lastCol/firstRow/lastRow` plus `tileCols(int)/tileRows(int)`
  (`floor(left/tile)` .. `ceil(right/tile)-1`, etc.) so an edge landing exactly
  on a tile boundary does NOT include the neighboring tile. `setCenter(x,y)`
  moves the box without changing its size; the center fields are mutable and
  width/height are final. No Swing/AWT imports — pure geometry so it is testable
  headless.

- **`src/HitboxTest.java`** (new, then supplied as the authoritative JUnit 5
  spec by the user) — Left unchanged per instructions. It is JUnit Jupiter and
  pins the API/behaviors above. Run via the downloaded
  `junit-platform-console-standalone` jar in `lib/` (already covered by
  `.gitignore`'s `*.jar`). **All 10 tests pass.**

- **`src/Player.java`** — Gave the player a `Hitbox` sized to the rendered
  sprite footprint (64×64, since `MainCharacter.png` is 32×32 at `SCALE = 2`).
  Added `getHitbox()` and a private `updateHitbox()` that re-centers the box on
  the current `x/y`; called at the end of `movePlayer(...)` and every return
  path of `moveTowards(...)`. Only the center moves; width/height stay fixed.

- **`src/GamePanel.java`** — Added a debug overlay: `drawDebugHitbox(Graphics2D)`
  called at the end of `paintComponent` draws a translucent red outline of the
  player's hitbox plus a center crosshair, on top of sprites/map, so the
  collision extent is visible while the character moves.

**Build status:** `javac -cp lib/junit-platform-console-standalone.jar -d out src/*.java`
compiles the whole project cleanly; the JUnit console reports 10/10 passing.

---

## 2026-12-04 — GameMap grid + tile rendering in GamePanel

Built the tile grid model and wired its rendering into the panel. Changes:

- **`src/GameMap.java`** — Turned it into the world's grid/data model: a
  `TileType[][] tiles` (row × col) with two constructors (build from an
  existing grid, or allocate an all-`GROUND` grid by size), a shared
  `TILE_SIZE` constant, and accessors (`getRows/getCols/getTileSize/
  getWidth/getHeight`, `getTile`, `setTile`, `inBounds`). No drawing logic
  lives here — per the requested split, GameMap only holds the grid.

- **`src/GamePanel.java`** — Added a `GameMap gameMap` field with a
  `setGameMap(...)` setter and a private `drawMap(Graphics2D)` that loops the
  grid and **switches on each cell's `TileType`** to pick a color
  (RIVER/WALL/BUSH/GROUND), filling that tile's square. `paintComponent`
  now calls `drawMap(g2)` before painting sprites so terrain renders behind
  them. `drawMap` is a no-op when no map is set, so the panel still works
  standalone. No other classes were changed.

**Build status:** `javac -d out src/*.java` compiles cleanly (`BUILD_OK`).
Note: `Main` does not yet construct/assign a `GameMap`, so nothing extra is
drawn until a map is set via `panel.setGameMap(...)`.

---

## 2026-12-04 — Control-mode toggle (WASD vs MOUSE) + click-to-move

Added a bottom on-screen toggle asking the player whether they want WASD or
MOUSE control, and built MOUSE control as straight-line click-to-move (no path
finding yet). Changes:

- **`src/Game.java`** — Added a `ControlMode` enum (`WASD`, `MOUSE`), a current
  `mode` (defaults to `WASD` so prior behavior is unchanged), and mouse-target
  state (`targetX/targetY/hasTarget`) with `setMode(...)`,
  `setMouseTarget(x, y)`, and getters the panel uses to render. `update(...)`
  now branches: in `MOUSE` mode it advances the player toward the target via
  `player.moveTowards(...)` and clears the target on arrival; in `WASD` mode it
  keeps calling `player.movePlayer(...)`. Switching modes clears any pending
  target so a stale click doesn't keep moving the player.

- **`src/Player.java`** — Added `moveTowards(double targetX, double targetY,
  double dt)`: moves in a straight line toward the point at `baseSpeed`
  (px/sec), capped at `baseSpeed * dt` per tick and clamped so it never
  overshoots; snaps to the target once within `ARRIVAL_EPS` and returns
  `false` (done) / `true` (still moving).

- **`src/GamePanel.java`** — Switched to a `BorderLayout`; added a bottom
  control-mode bar (`buildModeSelector()`) with `WASD` and `MOUSE` buttons
  (`updateModeButtons()` highlights the active one and returns focus to the
  panel). The panel's `MouseAdapter` now records a click as a move target when
  in `MOUSE` mode (world coords == panel pixels). `paintComponent` draws a
  dashed white guide line from the player to the target plus a red marker dot
  via `drawMouseGuide(...)` while a `MOUSE` target is active.

**Follow-up fix:** The first version highlighted the active mode by
disabling the inactive button, which made `MOUSE` unclickable while in the
default `WASD` mode. `updateModeButtons()` now keeps both buttons always
enabled and marks the active one with a bold font via `markActive(...)`.

**Build status:** `javac -d out src/*.java` compiles cleanly (`BUILD_OK`).
**Run:** `cd /Users/dangminh/Kiting-Practise && java -cp out Main` — click the
`MOUSE` button at the bottom, then click anywhere in the play area; the player
walks straight to that point and stops (WASD still works in `WASD` mode).

---

## 2026-12-04 — Continuous game loop + WASD control + speed/visual fixes

Implemented a controllable main character driven by the game simulation, with the
sprite as pure visualization. Changes:

- **`src/Game.java`** — Added `update(double dt, int xChange, int yChange)`, which
  advances exactly one tick by delegating to `player.movePlayer(...)`. It is called
  continuously by the panel's fixed-interval timer (not tied to key presses), so the
  game never pauses when the player is idle. With no input the deltas are `0` and the
  player stays put. Negative deltas move the player backward (left / up).

- **`src/GamePanel.java`** — Now constructed with a `Game`. Added:
  - A fixed timestep (`TICK_MS = 64`, `DT = TICK_MS / 1000.0`) so updates are
    clock-independent; the timer fires `game.update(DT, xChange(), yChange())` each tick.
  - A `KeyAdapter` tracking held WASD keys (W/S/A/D), translated to `-1/0/1` deltas via
    `xChange()` / `yChange()`.
  - `setPlayerSprite(PixelSprite)` and per-tick syncing of the sprite's paint position to
    `Player`'s x/y, so `PixelSprite` stays purely for drawing.
  - A `MouseAdapter` so clicking the panel re-grabs keyboard focus (survives alt-tab).

- **`src/PixelSprite.java`** — Removed the built-in vertical bobbing/animation
  (`animationStep * scale` offset and its increment) so the sprite renders exactly at the
  coordinates it's given. Added `setPosition(double x, double y)` for the panel to sync
  the visual with the player's true position. No game logic lives in this class.

- **`src/Player.java`** — Raised `baseSpeed` default from `1.0` to `20.0` for faster,
  more responsive movement. `movePlayer(xChange, yChange, dt)` already supports negative
  inputs for backward movement.

- **`src/Main.java`** — Wired the architecture: creates `Player(200, 200)` → `Game(player)`
  → `GamePanel(color, game)`, adds the player's `PixelSprite` and registers it as the
  visual to track. Calls `panel.requestFocusInWindow()` after the frame is shown (the panel
  previously lacked focus, which was the real reason WASD did nothing).

**Build status:** `javac -d out src/*.java` compiles cleanly (`BUILD_OK`).
**Run:** `cd /Users/dangminh/Kiting-Practise && java -cp out Main`, click the window once if needed, move with W/A/S/D.

---

## Earlier context (pre-existing / prior work, recorded for reference)

Captured from `log.md` and existing sources; these predate the Qwen WASD work above.

- **`src/Player.java`** (initial) — Holds player x/y (sprite center) and a base speed.
  `movePlayer(int xChange, int yChange)` moves by `change * baseSpeed`; later extended to
  `movePlayer(int xChange, int yChange, double dt)` to account for time since last update.
- **`src/PixelSprite.java`** (initial) — Loads a PNG and animates by self-driven bobbing
  with a render scale; image drawn at 2× size.
- **`src/GamePanel.java`** (initial) — `JPanel` with a sprite list and a `Timer` that just
  calls `repaint()`; `addSprite` and `paintComponent` that draws each sprite at its own x/y.
- **`src/Sprite.java`** — Interface: `draw(Graphics2D, x, y, frameW, frameH)`, `getX()`, `getY()`.
- **`assets/`** — `MainCharacter.png`, `meleeGhostChaser.png`, `rangedGhostShooter.png`.
- **`DECISIONS.md`** — Project 5 plan: power-boost twist (Dash/Flash/Heal/Rage/Ghost) and a
  14-step decomposition; step 2 is "Keyboard input: Arrow/WASD keys move the player"
  (this work satisfies the WASD portion of step 2).
