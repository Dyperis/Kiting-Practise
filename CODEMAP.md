# Code map (read this instead of scanning src/)

Plain javac project. Build + tests: `./build.sh`. All game logic is in map
pixels (32 px tiles); only GamePanel knows about screen scaling.

| File | Owns | Key methods |
|:---|:---|:---|
| `Main.java` | Creates JFrame, Player, Game, GamePanel (player now draws itself; no sprite object) | `main` |
| `Game.java` | **All game rules**: states (TITLE, PLAYING, PAUSED, LEVEL_CLEARED, DEFEAT, VICTORY), `LEVELS` table, loading levels, **N-skip testing shortcut** (`onNPressed`: in PLAYING advances via `loadLevel(levelIndex + 1)`, on the last level goes to VICTORY, no-op in other states), enemy spawning (`placeRandomly`), player movement + river factor + Ghost speed factor + wall collision, bush hiding, contact/damage, arrows, ice balls, attack rules, **boosts** (ground list, 3 held slots, 5s spawn timer, 5s expiry, pickup on touch, **Ghost/Rage effect timers**: speed x1.3 and arrow damage x1.2 for 5s, reset-on-reuse, **Dash**: 960 px/s for 0.2s = 192 px toward the cursor, wall-collides via save/move/restore, river-neutral, ignores WASD/click & blocks attack while active, cancels click-to-move, on-cursor-on-player keeps the boost, **Flash**: instant teleport toward the cursor, max 128 px (4 tiles; shorter when the cursor is closer), can cross walls but the landing must be fully in-map and clear of solids, steps back 4 px at a time to the first valid spot and keeps the boost when nothing valid is found, cancels click-to-move) | `update(dt, xChange, yChange)`, `loadLevel`, `tryAttack(cursorX, cursorY)`, `useBoost(slot, cursorX, cursorY)`, `tickDash(dt)`, `tryFlash(cursorX, cursorY)`, `isFlashSpotValid`, `spawnRandomBoost`, `getGhostTimeRemaining`, `getRageTimeRemaining`, `getDashTimeRemaining`, `setMouseTarget`, `onEnterPressed`, `onRPressed`, `onNPressed`, `isHidden`, getters for the panel |
| `GamePanel.java` | Swing panel: input (keys, mouse), game loop timer, **all drawing** (scale-to-fit transform, cached map image, player `draw`, enemies, arrows, ice balls, boosts (Heal/Ghost/Rage/Dash/Flash icons), HP bar, boost-slot HUD incl. active Ghost/Rage effect labels with time left, state banners (multi-line DEFEAT/VICTORY with retry/new-game hints), title screen (game name, goal, full control list, Enter line, Graphics2D `How to play (H)` button + in-panel how-to page closed by Esc/H), Graphics2D pause popup (Resume Esc / Restart level L / Restart game G / Quit Q; key + click), top-center `Stage N / 3` counter while PLAYING/PAUSED; Esc pauses (or quits on TITLE), `N` forwards to `game.onNPressed`). Bottom bar holds ONLY the WASD/MOUSE mode toggle (the old Tutorial button is gone). Keys 1/2/3 call `game.useBoost` with the cursor mapped to map coords | `paintComponent`, `setGameMap`, `drawMap`, `drawTitle`, `drawHowToPlay`, `drawStateOverlay`, `drawPauseMenu`, `choosePauseOption`, `drawStageCounter`, `useBoostNow`, `drawBoosts`, `drawBoostHud`, `boostTexture` |
| `Player.java` | Player position, speed, HP, hitbox (24x30), idle/walk flipbook + facing | `movePlayer`, `moveTowards`, `setPosition`, `updateAnimation`, `draw`, `takeDamage`, `heal`, `refillHealth` |
| `Boost.java` | A single power-up: type (`HEAL`/`GHOST`/`RAGE`/`DASH`/`FLASH`), position, 24x24 hitbox, ground-expiry countdown, effect application (only HEAL acts in `apply`; Ghost/Rage/Dash/Flash state lives in Game) | `tick(dt)`, `apply(player, cursorX, cursorY)`, `setPosition`, getters |
| `Enemy.java` | Abstract enemy (+ nested `Melee`, `Ranged`): position, HP, hitbox, 2-frame flipbook + facing, own PathFollower, attack cooldown | `update(map, player, hidden, dt)`, `repathTo`, `computeTarget`, `draw` |
| `Arrow.java` | Player's homing arrow (8x8 tip hitbox, damage) | `update(dt)`, `hasHit()` |
| `IceBall.java` | Ranged enemy's projectile (aimed once, does not curve) | `update(dt)`, `hasHit()`, `shouldExpire()` |
| `PathFollower.java` | Follows A* waypoints for any `Mover` (Player, Enemy); re-paths every 0.4 s; wall sliding | `setGoal`, `setTarget`, `update(map, mover, dt)` |
| `Pathfinder.java` | Footprint-aware A* (8 dirs, no corner cutting, river cost 2) | `findPath(map, hitbox, goalX, goalY)`, `findPath(map, r0, c0, r1, c1)`, `tileCost` |
| `GameMap.java` | Tile grid, text map loading, collision queries | `fromText`, `getTile`, `getTileAtPixel`, `inBounds`, `collidesWithSolid(hitbox)` |
| `Maps.java` | Map text: `MAP_01`, `MAP_02`, `MAP_03` (44x24) | — |
| `TileType.java` | GROUND, WALL, RIVER, BUSH | `isSolid` |
| `Hitbox.java` | Center-based box geometry, no Swing | `overlaps`, `tileRows`, `tileCols`, `setCenter` |
| `PixelSprite.java` / `Sprite.java` | Starter sprite drawing (player image at 2x) | `draw`, `setPosition` |
| `JUnitTest.java` | JUnit tests (Hitbox, Pathfinder routing rules, PathFollower waypoint following, GameMap loading/collision/pixel-lookup, river half-speed rule via Game+Player) — all project tests live here | — |

Assets: `assets/` (player, enemies with animation frames, arrow, ice ball, boost icons).

## Rules that apply everywhere
- Game owns the rules; entities only store state and move; GamePanel only draws and forwards input.
- Indexed for loops only, no for-each.
- Don't edit `JUnitTest.java` or write Javadoc unless the task says so.
