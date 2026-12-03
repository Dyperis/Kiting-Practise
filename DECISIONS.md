# Project 5 Decision Log
**Name:** Dang Phan
**Extra Feature (Twist):** Every 10 seconds one of 5 special power boost (Dash,Flash, Heal, Rage, Ghost) to help you will spawn.
**Why it is the right size:** It introduces incentive for you to take risks when moving around the map. Because abilities let you recover from past mistakes, you are incentivized to at least try to take these power boosts. JUnit Test will verify that all boosts give the correct boost, players can't have more than 3, boosts expiring after not being picked up, flashing and dash can't clip player into terrains. 

## Decomposition
| Step | Feature | Oracle |
|:---|:---|:---|
| 1 | Simple map + player sprite renders on screen | eyes |
| 2 | Keyboard input: Arrow/WASD keys move the player | eyes |
| 3 | Mouse input: Mouse can be used to move the player but mainly for aiming | eyes/test |
| 4 | Add Player Attack: using mouse input to shoot arrows with its own hitbox| eyes/test |
| 5 | Collision detection: Solid walls block player movement, Rivers slow player down Bush prevent enemy from seeing you but you can't hit them| test / run |
| 6 | Enemy Type 1: Melee chaser moves toward player | eyes + run |
| 7 | Hitbox for enemy and players, implementing a damage and health | test / run |
| 8 | Victory / Defeat conditions & state triggers | test / run |
| 9 | Game Screens: Title screen, UI status HUD, Win/Lose screens | eyes |
| 10 | Level Progression: Level 1 to Level 3 loading | test / run |
| 11 | Enemy Type 2: Shooter patrols and fires skillshots | test / eyes |
| 12 | Visual polish: Sprite animations (walk cycles) | eyes |
| 13 | Twist Part 1: Add abilities boosts (Flash: Instant teleport short range but can go through wall, Dash: medium distance moved but can't go through wall, Ghost: 5s 30% Speed Boost, Heal: Restore 10% of health, Rage: 5s 20% Damage boost) and test their applications | test / run |
| 14 | Twist Part 2: Make sure players can't hold too many abilities. All boosts expire if not picked up after 5 seconds| test |
