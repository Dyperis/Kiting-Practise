import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LevelProgressionTest {
    private final Player player = new Player(48.0, 80.0);
    private final Game game = new Game(player);

    private void defeatRemainingEnemies() {
        for (Enemy enemy : game.getEnemies()) {
            enemy.takeDamage(enemy.getHealth());
        }
        game.update(0.016, 0, 0);
    }

    private void assertRoster(int melee, int ranged) {
        assertEquals(melee + ranged, game.getEnemies().size());
        assertEquals(melee, game.getEnemies().stream().filter(Enemy.Melee.class::isInstance).count());
        assertEquals(ranged, game.getEnemies().stream().filter(Enemy.Ranged.class::isInstance).count());
    }

    @Test
    void titleFreezesGameplayUntilEnterStartsLevelOne() {
        assertEquals(Game.GameState.TITLE, game.getState());
        game.onRPressed();
        game.setMouseTarget(128, 80);
        game.update(0.5, 1, 1);
        assertEquals(Game.GameState.TITLE, game.getState());
        assertFalse(game.isHasTarget());
        assertFalse(game.tryAttack(128, 80));
        assertEquals(48.0, player.getX());
        assertEquals(80.0, player.getY());
        assertTrue(game.getEnemies().isEmpty());

        game.onEnterPressed();
        assertEquals(Game.GameState.PLAYING, game.getState());
        assertEquals(1, game.getLevelNumber());
        assertRoster(2, 2);
        assertEquals(game.getMap().getWidth() / 2.0, player.getX());
        assertEquals(game.getMap().getHeight() / 2.0, player.getY());
    }

    @Test
    void clearedLevelsAdvanceAfterTwoSecondsAndFinalVictoryRestartsAtOne() {
        game.onEnterPressed();
        player.takeDamage(15);
        defeatRemainingEnemies();
        assertEquals(Game.GameState.LEVEL_CLEARED, game.getState());

        game.update(1.5, 0, 0);
        assertEquals(1, game.getLevelNumber());
        assertEquals(Game.GameState.LEVEL_CLEARED, game.getState());
        game.update(0.5, 0, 0);
        assertEquals(Game.GameState.PLAYING, game.getState());
        assertEquals(2, game.getLevelNumber());
        assertRoster(2, 5);
        assertEquals(player.getMaxHealth(), player.getHealth());

        defeatRemainingEnemies();
        assertEquals(Game.GameState.LEVEL_CLEARED, game.getState());
        game.update(2.0, 0, 0);
        assertEquals(Game.GameState.PLAYING, game.getState());
        assertEquals(3, game.getLevelNumber());
        assertRoster(3, 7);
        defeatRemainingEnemies();
        assertEquals(Game.GameState.VICTORY, game.getState());

        game.update(3.0, 1, 0);
        assertEquals(Game.GameState.VICTORY, game.getState());
        game.onRPressed();
        assertEquals(Game.GameState.PLAYING, game.getState());
        assertEquals(1, game.getLevelNumber());
        assertRoster(2, 2);
    }

    @Test
    void defeatTakesPriorityOverClearingAndRetryReloadsTheSameLevel() {
        game.onEnterPressed();
        defeatRemainingEnemies();
        game.update(2.0, 0, 0);
        assertEquals(2, game.getLevelNumber());

        // Both death and an empty roster will be visible on this tick.
        player.takeDamage(player.getHealth());
        defeatRemainingEnemies();
        assertEquals(Game.GameState.DEFEAT, game.getState());
        assertTrue(game.getEnemies().isEmpty());
        game.update(3.0, 0, 0);
        assertEquals(Game.GameState.DEFEAT, game.getState());

        game.onRPressed();
        assertEquals(Game.GameState.PLAYING, game.getState());
        assertEquals(2, game.getLevelNumber());
        assertEquals(player.getMaxHealth(), player.getHealth());
        assertRoster(2, 5);
    }

    @Test
    void advancingClearsBothKindsOfProjectileAndTheClickTarget() {
        game.onEnterPressed();
        game.getEnemies().clear();
        Enemy shooter = game.addEnemy(new Enemy.Ranged(player.getX() + 128, player.getY(), 0));
        game.update(0.016, 0, 0);
        assertEquals(1, game.getIceBalls().size());
        assertTrue(game.tryAttack(shooter.getX(), shooter.getY()));
        assertEquals(1, game.getArrows().size());
        game.setMode(Game.ControlMode.MOUSE);
        game.setMouseTarget(player.getX() + 64, player.getY());
        assertTrue(game.isHasTarget());

        defeatRemainingEnemies();
        assertEquals(Game.GameState.LEVEL_CLEARED, game.getState());
        game.update(2.0, 0, 0);
        assertEquals(Game.GameState.PLAYING, game.getState());
        assertEquals(2, game.getLevelNumber());
        assertTrue(game.getArrows().isEmpty());
        assertTrue(game.getIceBalls().isEmpty());
        assertFalse(game.isHasTarget());
    }
}
