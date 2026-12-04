# Qwen Change Log

> **Maintenance rule:** Every time the user *accepts* changes made by Qwen (the assistant),
> this file must be updated with a new dated entry describing what was changed and why.
> Newest entries go at the top.

Project: **Kiting Trainer** (Java / Swing pixel-art kiting practice game).
Workspace: `/Users/dangminh/Kiting-Practise`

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
