# Project 5 Decision Log
**Name:** Dang Phan
**Extra Feature (Twist):** Every 5 seconds, one of 5 special power boosts (Dash, Flash, Heal, Rage, Ghost) spawns to help you.
**Why it is the right size:** It gives you an incentive to take risks when moving around the map. Because abilities let you recover from past mistakes, you are encouraged to at least try to grab these power boosts. JUnit tests will verify that every boost gives the correct effect, players can't hold more than 3, boosts expire if not picked up, and Flash and Dash can't clip the player into terrain.

## Decomposition
| Step | Feature | Oracle |
|:---|:---|:---|
| 1 | Player sprite renders on screen | eyes |
| 2 | Keyboard input: Arrow/WASD keys move the player | eyes |
| 3 | Mouse input: the mouse can be used to move the player | eyes/test |
| 4 | Collision detection: first map, solid walls block player movement, rivers slow the player down, bushes prevent enemies from seeing you but you can't hit them | test / run |
| 5 | Enemy Type 1: Melee chaser moves toward the player | eyes + run |
| 6 | Enemy Type 2: Shooter patrols and fires skillshots | test / eyes |
| 7 | Hitboxes for enemies and players, implementing damage and health | test / run |
| 8 | Add Player Attack: use mouse input to shoot arrows with their own hitbox, aiming with the mouse | eyes/test |
| 9 | Victory / Defeat conditions & state triggers | test / run |
| 10 | Game Screens: Title screen, UI status HUD, Win/Lose screens | eyes |
| 11 | Level Progression: Level 1 to Level 3 loading | test / run |
| 12 | Twist Part 1: Add ability boosts (Flash: instant short-range teleport that can go through walls, Dash: medium-distance move that can't go through walls, Ghost: 5 s 30% speed boost, Heal: restore 10% of health, Rage: 5 s 20% damage boost) and test their effects | test / run |
| 13 | Twist Part 2: Make sure players can't hold too many abilities. All boosts expire if not picked up after 5 seconds | test |
| 14 | Visual polish: Sprite animations (walk cycles) | eyes |

## Grader Tour
| Requirement | Where to see it |
|:---|:---|
| Two kinds of opponents | Melee opponents chase you around and deal melee damage to you. Ranged opponents chase you until they are close enough to shoot ice balls at you. |
| Three kinds of things in the world | Walls block you, rivers slow you down by half, and bushes hide you from enemies, but you can't fight back. |
| Three stages | Levels 1 to 3. Press N to skip to the next level. |
| Animation | The player and both ghost enemies move their feet while walking and turn to face the direction they're moving. | 
| Twist | Every 5 seconds, one of 5 special power boosts (Dash, Flash, Heal, Rage, Ghost) spawns and despawns after 5 s. You can pick them up (max of 3) and use them with the 1, 2, 3 keys. | 

### Entry 1 — Step 2: Keyboard Movement
Prompt(s):   "Make update(dt) in Game.java that runs one tick every time there is a player input. Then make GamePanel take in WASD input and Game use that to tell Player.java where the player is. Then change Main to accommodate these changes so I can control the main character sprite with WASD."
Result:      Rejected the first diff: the game loop Qwen created only updated when a key was pressed, which meant the game didn't run if the player was AFK. Re-prompted: "If game.update only runs when a key is pressed, then not pressing a key pauses the game. Make the game run update consistently by itself, not dependent on the system clock. PixelSprite is only for painting." Second diff: Accepted: added TICK_MS so the game doesn't depend on the system clock.
Verified by: Ran Main and pressed WASD to see if the sprite moved, but nothing happened. Also, the sprite was drawn with x/y as its top-left corner instead of its center.
Went wrong:  Spec gap: my first prompt asked for input-driven ticks. Knowledge gap: I told Qwen WASD control was not working, and it diagnosed that the problem was a missing requestFocusInWindow(). I accepted it, re-tested, and the controls worked. The corner/center problem had to be fixed on my own by calculating a new corner from the center x/y.

### Entry 2 — Step 3: Mouse Control
Prompt(s):   Add a button at the bottom of the screen asking whether the player wants WASD or MOUSE control. Build mouse control that works by getting the coordinates of where the mouse was clicked. Move the player to that position based on the player's speed. No pathfinding yet.
Result:      ACCEPTED: GamePanel uses BorderLayout and adds buildModeSelector() and updateModeButtons() to switch to mouse control. Added moveToward() in Player.java specifically to accommodate mouse control.
Verified by: Ran Main, but I could not click the Mouse button at all to test it.
Went wrong:  Knowledge gap: I told Qwen the Mouse button couldn't be clicked, and it diagnosed that in the default mode (WASD) the mouse button was set to be unclickable, then fixed it with setEnabled(true). Re-tested: the sprite now moves to where the mouse is clicked.

### Entry 3 — Step 4: Hitboxes
Prompt(s):   Create Hitbox.java: center x/y plus width/height, with left/right/top/bottom and overlaps(Hitbox other). Touching edges do NOT count as overlapping. Add a red box around the player for visual clarity while debugging.
Result:      ACCEPTED: created the Hitbox class, which takes the x/y center and calculates the hitbox area based on the width and height of any object.
Verified by: JUnit tests written specifically for hitboxes.
Went wrong:  Knowledge gap: I noticed there was no way to move the hitbox; once it was declared, it stayed in that position forever. So I told Qwen: "Make a method to update the Hitbox. Only the center x/y coordinates change when moving."


### Entry 4 — Step 5: A* Pathfinding
Prompt(s):   Add A* pathfinding on the tile grid. Tile cost: GROUND 1, BUSH 1, RIVER 2, WALL not walkable.
Result:      ACCEPTED: created the Pathfinder with the A* algorithm.
Verified by: The code looks similar to publicly available GitHub repos on A*.
Went wrong:  Nothing

### Entry 5 — Steps 5, 6: Enemies
Prompt(s):   Create Enemy.java with subclasses Melee and Ranged. Use the same A* pathfinding as mouse control for enemies to chase the player. Game holds a list of enemies.
Result:      Rejected: the list of enemies was put in Enemy.java instead of Game. Re-prompted: "The list of enemies should be in Game.java instead. Collision (save, move, restore) and the enemy-touches-player check should live in Game." Second diff: Accepted: Enemy.java uses a shared PathFollower to chase the player, and Game now holds the enemies list.
Verified by: Ran Main to see if the enemy sprites were drawn correctly. They were, but the enemies were not chasing the player.
Went wrong:  Knowledge gap: I told Qwen that the enemies were not chasing the player at all. It diagnosed the problem: the Pathfinder was constantly recalculating the path instead of following it, so it added a timer between recalculations. I re-ran the game: enemies followed the player but got stuck on water tiles (which slow them down by 50%), so I told Qwen that sprites get stuck on water tiles. Qwen fixed the issue by refreshing the goal coordinates without forcing a recompute. I accepted both changes and re-ran it: the enemies now actively chase the player.

### Entry 6 — Steps 6–7: Health, damage and ranged attacks
Prompt(s):   "Melee enemy damage the player but there is a brief frame after they damage the player where they cant deal damage again. Ranged enemy shoot at player every 3s if they are in ranged (500) "
Result:      Accepted: created a projectile for the ranged enemy and added a cooldown before a melee enemy can attack you again.
Verified by: Ran Main and checked with my eyes: enemies are deleted when they die, and health is calculated correctly. The enemy projectile used the same A* pathfinding, which meant it curved and chased you across the map.
Went wrong:  Spec gap: I never said the ice ball should be a skillshot. Fix: "Make the ice ball move toward the player but don't recalculate the path after it has been shot." Test: the ice ball no longer chases the player.

### Entry 7 — Steps 9 & 11: Levels and win/lose
Prompt(s):   "Add levels and win/lose. Level 1: MAP_03, 4 enemies; level 2: MAP_01, 7 enemies; level 3: MAP_02, 10 enemies. Clear a level by killing every enemy."
Result:      ACCEPTED: Game now has a LEVELS table; loadLevel() builds the map, player, enemies and projectiles.
Verified by: Playtested all 3 levels: clearing one let you go to the next, dying shows Defeat, and beating level 3 shows Victory.
Went wrong:  Nothing

### Entry 8 — Steps 12–13: Boost system (twist)
Prompt(s):   Built each boost separately:
             - "Build Boost: spawns every 5 s, expire after 5s. Player can pickup on hitbox contact, max 3 held, and build Heal (heals 10% of max health but never goes above max)."
             - Then Ghost + Rage, then Dash, then Flash.
Result:      ACCEPTED all diffs. Game owns the boost list, the 3 held slots and useBoost().
Verified by: Played it: Heal never over-heals, Rage and Ghost don't stack when you use two at a time, Dash stops at walls, and Flash crosses walls but never clips inside one.
Went wrong:  Nothing


## Sprite Sources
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

Pictures drawn in code with Graphics2D (no file): HP bars, state banners, title and help screens, boost slot frames, red debug hitboxes.
