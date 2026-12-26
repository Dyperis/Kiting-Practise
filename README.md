# Kiting Practise

> **This Java version is finished and won't be worked on anymore.** The next version is being written in C# with Godot, in a new repo: [Kite God](https://github.com/Dyperis/Kite-God). The final Java version is tagged `project5-final`.

## Game's goal
Getting you familiar and good an kiting, a mechanics about shooting, moving then shooting the game.
The game aim for you to be mindful about spacing, the environment around you and the different power up that spawns.

## How to run
Run this from the top folder because of assets: 
```bash
javac -cp junit-platform-console-standalone-1.14.3.jar *.java
java -jar junit-platform-console-standalone-1.14.3.jar execute -cp . --scan-class-path
java Main.java
```

## Controls
- Press enter to start the game
- You can switch to either WASD control or mouse control at the bottom panal
- After you pick up a power boost, you can use it using 1,2,3 keys
- For WASD, use WASD to move, space to shoot, remember that you need to have your cursor over the enemies to shoot
- For Mouse control, use your cursor to click where you want to go, A to shoot, remember that you need to have your cursor over the enemies to shoot
- Press N to skip a level, Esc to pause, R to retry
