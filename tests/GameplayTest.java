import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameplayTest {
    private static final double FRAME = 0.016;
    private static final double EPS = 0.000001;
    private Game game;
    private Player player;
    private Enemy target;

    @BeforeEach
    void startLevelWithOneStationaryOpponent() {
        player = new Player(0.0, 0.0);
        game = new Game(player);
        game.onEnterPressed();
        game.getEnemies().clear();
        target = game.addEnemy(new Enemy.Melee(player.getX() + 64, player.getY(), 0));
    }

    // All games share level maps, so each test locates existing terrain.
    private Hitbox firstTileOf(TileType... strip) {
        GameMap map = game.getMap();
        for (int row = 0; row < map.getRows(); row++) {
            for (int col = 0; col <= map.getCols() - strip.length; col++) {
                int i = 0;
                while (i < strip.length && map.getTile(row, col + i) == strip[i]) {
                    i++;
                }
                if (i == strip.length) {
                    return map.getTileHitbox(row, col);
                }
            }
        }
        throw new AssertionError("Missing terrain for this test: " + Arrays.toString(strip));
    }

    @Test
    void keyboardMovementAgainstAWallRestoresPlayerAndHitbox() {
        Hitbox ground = firstTileOf(TileType.GROUND, TileType.WALL);
        double startX = ground.right() - player.getHitbox().getWidth() / 2;
        double startY = ground.getCenterY();
        player.setPosition(startX, startY);

        game.update(FRAME, 1, 0);
        assertEquals(startX, player.getX(), EPS);
        assertEquals(startY, player.getY(), EPS);
        assertEquals(startX, player.getHitbox().getCenterX(), EPS);
        assertFalse(game.getMap().collidesWithSolid(player.getHitbox()));

        game.update(FRAME, -1, 0);
        assertTrue(player.getX() < startX);
        assertEquals(player.getX(), player.getHitbox().getCenterX(), EPS);
    }

    @Test
    void clickingInsideAWallKeepsThePlayerAtTheWallEdge() {
        Hitbox ground = firstTileOf(TileType.GROUND, TileType.WALL);
        double startX = ground.right() - player.getHitbox().getWidth() / 2;
        double startY = ground.getCenterY();
        player.setPosition(startX, startY);
        game.setMode(Game.ControlMode.MOUSE);
        game.setMouseTarget(ground.right() + game.getMap().getTileSize() / 2.0, startY);

        for (int frame = 0; frame < 10; frame++) {
            game.update(FRAME, 0, 0);
            assertEquals(startX, player.getX(), EPS);
            assertEquals(startY, player.getY(), EPS);
            assertFalse(game.getMap().collidesWithSolid(player.getHitbox()));
        }
    }

    @Test
    void leavingARiverRestoresFullSpeedOnTheNextTick() {
        Hitbox river = firstTileOf(TileType.RIVER, TileType.GROUND);
        double startX = river.right() - 1;
        player.setPosition(startX, river.getCenterY());
        player.speedUp(400);

        game.update(0.02, 1, 0);
        assertEquals(startX + 4, player.getX(), EPS);
        game.update(0.02, 1, 0);
        assertEquals(startX + 4 + 8, player.getX(), EPS);
    }

    @Test
    void clickMovementCrossesARiverWithoutTurningBack() {
        Hitbox river = firstTileOf(TileType.RIVER, TileType.RIVER, TileType.RIVER, TileType.GROUND);
        double shoreX = river.getCenterX() + 3 * game.getMap().getTileSize();
        // A click between tile centers used to send the player back to the previous center.
        player.setPosition(river.getCenterX() + 6, river.getCenterY());
        player.speedUp(72);
        game.setMode(Game.ControlMode.MOUSE);
        game.setMouseTarget(shoreX, player.getY());

        for (int frame = 0; frame < 250 && game.isHasTarget(); frame++) {
            double previousX = player.getX();
            game.update(FRAME, 0, 0);
            assertTrue(player.getX() >= previousX - EPS, "player reversed while crossing");
            assertFalse(game.getMap().collidesWithSolid(player.getHitbox()));
        }
        assertFalse(game.isHasTarget(), "player should reach the bank within four seconds");
        assertEquals(shoreX, player.getX(), EPS);
        assertEquals(river.getCenterY(), player.getY(), EPS);
    }

    @Test
    void aBushPreventsContactDamageAndShootingUntilThePlayerLeaves() {
        Hitbox bush = firstTileOf(TileType.BUSH, TileType.GROUND);
        player.setPosition(bush.getCenterX(), bush.getCenterY());
        target.setPosition(player.getX(), player.getY());

        game.update(FRAME, 0, 0);
        assertTrue(game.isPlayerHidden());
        assertFalse(game.isTouched());
        assertEquals(player.getMaxHealth(), player.getHealth());
        assertFalse(game.tryAttack(target.getX(), target.getY()));

        player.setPosition(bush.getCenterX() + game.getMap().getTileSize(), bush.getCenterY());
        game.update(FRAME, 0, 0);
        assertFalse(game.isPlayerHidden());
        assertTrue(game.tryAttack(target.getX(), target.getY()));
    }

    @Test
    void wasdPlayerMustStopBeforeFiring() {
        game.update(FRAME, 1, 0);
        assertFalse(game.tryAttack(target.getX(), target.getY()));
        assertTrue(game.getArrows().isEmpty());
        game.update(FRAME, 0, 0);
        assertTrue(game.tryAttack(target.getX(), target.getY()));
    }

    @Test
    void onlyASuccessfulMouseAttackCancelsTheClickDestination() {
        game.setMode(Game.ControlMode.MOUSE);
        game.setMouseTarget(player.getX() + 32, player.getY());
        assertTrue(game.isHasTarget());

        assertFalse(game.tryAttack(0, 0));
        assertTrue(game.isHasTarget());
        assertTrue(game.tryAttack(target.getX(), target.getY()));
        assertFalse(game.isHasTarget());
    }

    @Test
    void wallBlocksAnOtherwiseInRangeShot() {
        Hitbox ground = firstTileOf(TileType.GROUND, TileType.WALL, TileType.WALL, TileType.GROUND);
        int tile = game.getMap().getTileSize();
        player.setPosition(ground.getCenterX(), ground.getCenterY());
        target.setPosition(player.getX() + 3 * tile, player.getY());

        assertFalse(game.tryAttack(target.getX(), target.getY()));
        assertTrue(game.getArrows().isEmpty());
    }

    @Test
    void aVisibleTargetMustBeWithinAttackRange() {
        // On level 1, row 2 has clear sight from column 20 to the right-hand border.
        Hitbox bank = game.getMap().getTileHitbox(2, 20);
        player.setPosition(bank.getCenterX(), bank.getCenterY());
        target.setPosition(player.getX() + 680, player.getY());
        assertFalse(game.tryAttack(target.getX(), target.getY()));

        target.setPosition(player.getX() + 550, player.getY());
        assertTrue(game.tryAttack(target.getX(), target.getY()));
    }

    @Test
    void arrowTracksAMovingTargetHitsOnceAndRespectsTheOneSecondCooldown() {
        int startingHealth = target.getHealth();
        assertTrue(game.tryAttack(target.getX(), target.getY()));
        assertEquals(1, game.getArrows().size());
        assertFalse(game.tryAttack(target.getX(), target.getY()));

        game.update(0.0625, 0, 0);
        assertEquals(startingHealth, target.getHealth());
        target.setPosition(target.getX(), target.getY() - 48);
        game.update(0.1875, 0, 0);
        assertEquals(startingHealth - 10, target.getHealth());
        assertTrue(game.getArrows().isEmpty());

        game.update(0.5, 0, 0);
        assertFalse(game.tryAttack(target.getX(), target.getY()));
        assertEquals(startingHealth - 10, target.getHealth());
        game.update(0.25, 0, 0);
        assertTrue(game.tryAttack(target.getX(), target.getY()));
    }

    @Test
    void lethalArrowRemovesTheLastEnemyAndClearsTheLevel() {
        target.takeDamage(target.getHealth() - 10);
        assertTrue(game.tryAttack(target.getX(), target.getY()));
        game.update(0.25, 0, 0);

        assertTrue(target.isDead());
        assertTrue(game.getEnemies().isEmpty());
        assertTrue(game.getArrows().isEmpty());
        assertEquals(Game.GameState.LEVEL_CLEARED, game.getState());
    }

    @Test
    void continuousMeleeContactDamagesOncePerCooldown() {
        target.setPosition(player.getX(), player.getY());
        int fullHealth = player.getHealth();
        int damage = (int) target.getAttackDamage();
        game.update(FRAME, 0, 0);
        assertTrue(game.isTouched());
        assertEquals(fullHealth - damage, player.getHealth());
        game.update(0.5, 0, 0);
        assertEquals(fullHealth - damage, player.getHealth());
        game.update(0.25, 0, 0);
        assertEquals(fullHealth - 2 * damage, player.getHealth());
    }

    private Enemy startRangedEncounter() {
        game.getEnemies().clear();
        Enemy shooter = game.addEnemy(new Enemy.Ranged(player.getX() + 128, player.getY(), 0));
        game.update(FRAME, 0, 0);
        assertEquals(1, game.getIceBalls().size(), "ranged enemy should fire on sight");
        return shooter;
    }

    @Test
    void iceBallDamagesAStationaryPlayerOnce() {
        Enemy shooter = startRangedEncounter();
        for (int frame = 0; frame < 60; frame++) {
            game.update(FRAME, 0, 0);
        }
        assertEquals(player.getMaxHealth() - (int) shooter.getAttackDamage(), player.getHealth());
        assertTrue(game.getIceBalls().isEmpty());
    }

    @Test
    void dodgedIceBallFinishesAtTheOriginalTargetWithoutDealingDamage() {
        startRangedEncounter();
        IceBall ball = game.getIceBalls().get(0);
        double originalX = player.getX();
        double originalY = player.getY();
        player.setPosition(originalX, originalY - 64);

        for (int frame = 0; frame < 60; frame++) {
            game.update(FRAME, 0, 0);
        }
        assertEquals(player.getMaxHealth(), player.getHealth());
        assertTrue(game.getIceBalls().isEmpty());
        assertEquals(originalX, ball.getX(), EPS);
        assertEquals(originalY, ball.getY(), EPS);
    }
}
