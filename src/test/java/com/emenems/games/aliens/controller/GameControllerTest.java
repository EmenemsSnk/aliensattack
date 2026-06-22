package com.emenems.games.aliens.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emenems.games.aliens.GameConstants;
import com.emenems.games.aliens.GameMode;
import com.emenems.games.aliens.GameRules;
import com.emenems.games.aliens.GameSession;
import com.emenems.games.aliens.GameState;
import com.emenems.games.aliens.TournamentMenuState;
import com.emenems.games.aliens.audio.ArcadeSoundPlayer;
import com.emenems.games.aliens.gamemachines.Alien;
import com.emenems.games.aliens.gamemachines.AlienExplosion;
import com.emenems.games.aliens.gamemachines.AlienType;
import com.emenems.games.aliens.gamemachines.AlienMissile;
import com.emenems.games.aliens.gamemachines.Missile;
import com.emenems.games.aliens.gamemachines.PowerUp;
import com.emenems.games.aliens.gamemachines.PowerUpType;
import com.emenems.games.aliens.gamemachines.Spaceship;
import com.emenems.games.aliens.profiles.PlayerProfile;
import com.emenems.games.aliens.profiles.ProfileMenuState;
import com.emenems.games.aliens.profiles.ProfileStore;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameControllerTest {
    @TempDir
    private Path tempDir;

    @Test
    void tickDoesNotMoveObjectsWhileStartMenuIsShowing() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        Missile missile = new Missile(100, 100);
        missiles.add(missile);
        List<Alien> aliens = new ArrayList<>();
        Alien alien = new Alien(100, 100);
        aliens.add(alien);
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());

        controller.tick();

        assertEquals(100, missile.getY());
        assertEquals(100, alien.getY());
        assertEquals(GameState.START_MENU, controller.getGameState());
    }

    @Test
    void cleanupRemovesMissilesAbovePanel() {
        List<Missile> missiles = new ArrayList<>();
        Missile offscreen = new Missile(100, -GameConstants.COMPONENT_SIZE - 1);
        Missile visible = new Missile(100, 0);
        missiles.add(offscreen);
        missiles.add(visible);
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);

        controller.cleanupOffscreenObjects();

        assertEquals(1, missiles.size());
        assertSame(visible, missiles.getFirst());
    }

    @Test
    void cleanupRemovesAliensOutsidePanel() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        Alien belowPanel = new Alien(100, GameConstants.PANEL_HEIGHT + 1);
        Alien leftOfPanel = new Alien(-GameConstants.COMPONENT_SIZE - 1, 100);
        Alien rightOfPanel = new Alien(GameConstants.PANEL_WIDTH + 1, 100);
        Alien visible = new Alien(100, 100);
        aliens.add(belowPanel);
        aliens.add(leftOfPanel);
        aliens.add(rightOfPanel);
        aliens.add(visible);
        GameController controller = newController(missiles, aliens);

        controller.cleanupOffscreenObjects();

        assertEquals(1, aliens.size());
        assertSame(visible, aliens.getFirst());
    }

    @Test
    void missileAlienCollisionRemovesBothObjects() {
        List<Missile> missiles = new ArrayList<>();
        Missile missile = new Missile(100, 100);
        missiles.add(missile);
        List<Alien> aliens = new ArrayList<>();
        Alien alien = new Alien(100, 100);
        aliens.add(alien);
        List<AlienExplosion> explosions = new ArrayList<>();
        GameController controller = newController(missiles, aliens, explosions);

        controller.checkCollisionsWithMissile();

        assertEquals(0, missiles.size());
        assertEquals(0, aliens.size());
        assertEquals(1, explosions.size());
        assertEquals(100, explosions.getFirst().getX());
        assertEquals(100, explosions.getFirst().getY());
    }

    @Test
    void missileAlienCollisionAddsCurrentWaveScore() {
        List<Missile> missiles = new ArrayList<>();
        missiles.add(new Missile(100, 100));
        List<Alien> aliens = new ArrayList<>();
        aliens.add(new Alien(100, 100));
        GameController controller = newController(missiles, aliens);

        controller.checkCollisionsWithMissile();

        assertEquals(10, controller.getScore());
    }

    @Test
    void firstHitOnSpecialAlienConsumesMissileWithoutKillSideEffects() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<AlienExplosion> explosions = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        Alien specialAlien = Alien.special(100, 100, 0);
        missiles.add(new Missile(100, 100));
        aliens.add(specialAlien);
        CountingDropRandom random = new CountingDropRandom(0.0);
        GameController controller = new GameController(
            new Spaceship(500, 600),
            missiles,
            new ArrayList<>(),
            aliens,
            explosions,
            powerUps,
            null,
            random,
            new SilentSoundPlayer()
        );

        controller.checkCollisionsWithMissile();

        assertEquals(0, missiles.size());
        assertEquals(1, aliens.size());
        assertSame(specialAlien, aliens.getFirst());
        assertTrue(specialAlien.isDamaged());
        assertEquals(0, controller.getScore());
        assertEquals(0, explosions.size());
        assertEquals(0, powerUps.size());
        assertEquals(0, random.doubleCalls);
    }

    @Test
    void secondHitOnSpecialAlienAppliesNormalKillEffectsOnce() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<AlienExplosion> explosions = new ArrayList<>();
        Alien specialAlien = Alien.special(100, 100, 0);
        missiles.add(new Missile(100, 100));
        missiles.add(new Missile(100, 100));
        aliens.add(specialAlien);
        CountingDropRandom random = new CountingDropRandom(0.5);
        GameController controller = new GameController(
            new Spaceship(500, 600),
            missiles,
            new ArrayList<>(),
            aliens,
            explosions,
            new ArrayList<>(),
            null,
            random,
            new SilentSoundPlayer()
        );

        controller.checkCollisionsWithMissile();

        assertEquals(0, aliens.size());
        assertEquals(10, controller.getScore());
        assertEquals(1, controller.getComboMultiplier());
        assertEquals(1, explosions.size());
        assertEquals(1, random.doubleCalls);
    }

    @Test
    void sameTickMultipleHitsDestroySpecialAlienOnlyOnce() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<AlienExplosion> explosions = new ArrayList<>();
        Alien specialAlien = Alien.special(100, 100, 0);
        missiles.add(new Missile(100, 100));
        missiles.add(new Missile(100, 100));
        missiles.add(new Missile(100, 100));
        aliens.add(specialAlien);
        CountingDropRandom random = new CountingDropRandom(0.5);
        GameController controller = new GameController(
            new Spaceship(500, 600),
            missiles,
            new ArrayList<>(),
            aliens,
            explosions,
            new ArrayList<>(),
            null,
            random,
            new SilentSoundPlayer()
        );

        controller.checkCollisionsWithMissile();

        assertEquals(0, aliens.size());
        assertEquals(10, controller.getScore());
        assertEquals(1, controller.getComboMultiplier());
        assertEquals(1, explosions.size());
        assertEquals(1, random.doubleCalls);
    }

    @Test
    void sameTickMultipleKillsCreateMultipleExplosions() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<AlienExplosion> explosions = new ArrayList<>();
        missiles.add(new Missile(100, 100));
        missiles.add(new Missile(200, 100));
        aliens.add(new Alien(100, 100, 0));
        aliens.add(new Alien(200, 100, 0));
        GameController controller = newController(missiles, aliens, explosions);

        controller.checkCollisionsWithMissile();

        assertEquals(2, explosions.size());
    }

    @Test
    void playingTicksExpireAlienExplosions() {
        List<AlienExplosion> explosions = new ArrayList<>();
        GameController controller = new GameController(
            new Spaceship(500, 680),
            new ArrayList<>(),
            new ArrayList<>(),
            new ArrayList<>(),
            explosions,
            new ArrayList<>(),
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        explosions.add(new AlienExplosion(100, 100));

        for (int tick = 0; tick < 11; tick++) {
            controller.tick();
            assertEquals(1, explosions.size());
        }

        controller.tick();

        assertEquals(0, explosions.size());
    }

    @Test
    void oneMissileCannotRemoveMultipleAliensInOneTick() {
        List<Missile> missiles = new ArrayList<>();
        Missile missile = new Missile(100, 100);
        missiles.add(missile);
        List<Alien> aliens = new ArrayList<>();
        Alien firstAlien = new Alien(100, 100);
        Alien secondAlien = new Alien(100, 100);
        aliens.add(firstAlien);
        aliens.add(secondAlien);
        GameController controller = newController(missiles, aliens);

        controller.checkCollisionsWithMissile();

        assertEquals(0, missiles.size());
        assertEquals(1, aliens.size());
        assertSame(secondAlien, aliens.getFirst());
    }

    @Test
    void heldArrowMovesSpaceshipOnEveryTickUntilReleased() {
        Spaceship spaceship = new Spaceship(500, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE - GameConstants.SPACESHIP_START_BOTTOM_MARGIN);
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);

        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.tick();
        controller.tick();
        controller.handleKeyReleased(KeyEvent.VK_RIGHT);
        controller.tick();

        assertEquals(startX() + 10, spaceship.getX());
        assertEquals(GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE - GameConstants.SPACESHIP_START_BOTTOM_MARGIN, spaceship.getY());
    }

    @Test
    void heldArrowMovementCannotMoveSpaceshipOutsidePanel() {
        Spaceship spaceship = new Spaceship(0, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE);
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);
        spaceship.moveTo(0, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE);
        aliens.clear();

        controller.handleKeyPressed(KeyEvent.VK_LEFT);
        controller.handleKeyPressed(KeyEvent.VK_DOWN);
        controller.tick();

        assertEquals(0, spaceship.getX());
        assertEquals(GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE, spaceship.getY());
    }

    @Test
    void tickAdvancesWaveAndSpawnsAliensWhenWaveIsCleared() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);
        aliens.clear();

        controller.tick();

        assertEquals(2, controller.getWave());
        assertEquals(6, aliens.size());
    }

    @Test
    void startingPlayActivatesWaveOneMessage() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());

        startPlaying(controller);

        assertTrue(controller.isWaveMessageActive());
        assertEquals(GameSession.WAVE_MESSAGE_DURATION_TICKS, controller.getWaveMessageTicks());
    }

    @Test
    void playingTicksAdvanceWaveMessageCountdown() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());

        startPlaying(controller);
        int startingTicks = controller.getWaveMessageTicks();
        controller.tick();

        assertEquals(startingTicks - 1, controller.getWaveMessageTicks());
    }

    @Test
    void clearingWaveRefreshesWaveMessageForNextWave() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);

        for (int tick = 0; tick < 10; tick++) {
            controller.tick();
        }
        assertTrue(controller.getWaveMessageTicks() < GameSession.WAVE_MESSAGE_DURATION_TICKS);

        aliens.clear();
        controller.tick();

        assertEquals(2, controller.getWave());
        assertTrue(controller.isWaveMessageActive());
        assertEquals(GameSession.WAVE_MESSAGE_DURATION_TICKS, controller.getWaveMessageTicks());
    }

    @Test
    void waveOneHasOnlyStandardAliensAndWaveTwoHasExactlyOneSpecialAlien() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens, new Random(1));

        startPlaying(controller);

        assertEquals(6, aliens.size());
        assertEquals(0, aliens.stream().filter(alien -> alien.getType() == AlienType.SPECIAL).count());

        aliens.clear();
        controller.tick();

        assertEquals(2, controller.getWave());
        assertEquals(6, aliens.size());
        assertEquals(1, aliens.stream().filter(alien -> alien.getType() == AlienType.SPECIAL).count());

        aliens.clear();
        controller.tick();

        assertEquals(3, controller.getWave());
        assertEquals(0, aliens.stream().filter(alien -> alien.getType() == AlienType.SPECIAL).count());
    }

    @Test
    void generatedWaveUsesVariedNonOverlappingTopFifthSpawnPoints() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens, new Random(1));
        startPlaying(controller);
        aliens.clear();

        controller.tick();

        Set<Integer> yValues = new HashSet<>();
        int topFifthLimit = GameConstants.PANEL_HEIGHT / 5;
        for (Alien alien : aliens) {
            assertTrue(alien.getY() <= topFifthLimit);
            yValues.add(alien.getY());
        }
        assertTrue(yValues.size() > 1);

        for (int first = 0; first < aliens.size(); first++) {
            Rectangle firstArea = alienArea(aliens.get(first));
            for (int second = first + 1; second < aliens.size(); second++) {
                assertFalse(firstArea.intersects(alienArea(aliens.get(second))));
            }
        }
    }

    @Test
    void generatedWavePositionsChangeBetweenWaves() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens, new Random(1));
        startPlaying(controller);
        aliens.clear();

        controller.tick();
        List<String> firstWavePositions = aliens.stream()
            .map(alien -> alien.getX() + "," + alien.getY())
            .toList();
        aliens.clear();
        controller.tick();
        List<String> secondWavePositions = aliens.stream()
            .map(alien -> alien.getX() + "," + alien.getY())
            .toList();

        assertFalse(firstWavePositions.equals(secondWavePositions));
    }

    @Test
    void spaceshipAlienCollisionRemovesOneLifeAndCollidingAlien() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        Alien otherAlien = new Alien(100, 100);
        aliens.add(otherAlien);
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);
        Alien collidingAlien = new Alien(startX(), startY());
        aliens.clear();
        aliens.add(collidingAlien);
        aliens.add(otherAlien);

        controller.checkCollisionsWithSpaceShip();

        assertEquals(2, controller.getLives());
        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(1, aliens.size());
        assertSame(otherAlien, aliens.getFirst());
    }

    @Test
    void thirdSpaceshipAlienCollisionEntersGameOver() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);
        aliens.clear();

        aliens.add(new Alien(startX(), startY()));
        controller.checkCollisionsWithSpaceShip();
        aliens.add(new Alien(startX(), startY()));
        controller.checkCollisionsWithSpaceShip();
        aliens.add(new Alien(startX(), startY()));
        controller.checkCollisionsWithSpaceShip();

        assertEquals(0, controller.getLives());
        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals("GAME OVER", controller.getGameOverTitle());
    }

    @Test
    void alienReachingBottomEntersGameOverWithAliensWinTitle() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        aliens.add(new Alien(100, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE));
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);
        aliens.clear();
        aliens.add(new Alien(100, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE));

        controller.tick();

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals("ALIENS WIN", controller.getGameOverTitle());
    }

    @Test
    void spaceshipAlienCollisionActivatesHitFeedbackTemporarily() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);
        aliens.clear();
        aliens.add(new Alien(startX(), startY()));

        controller.checkCollisionsWithSpaceShip();

        assertTrue(controller.isHitFeedbackActive());

        for (int tick = 0; tick < 18; tick++) {
            controller.tick();
        }

        assertFalse(controller.isHitFeedbackActive());
    }

    @Test
    void tickDoesNotMoveObjectsWhileGameOver() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        Missile missile = new Missile(100, 100);
        missiles.add(missile);
        List<Alien> aliens = new ArrayList<>();
        Alien stationaryAlien = new Alien(100, 100);
        aliens.add(stationaryAlien);
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);
        aliens.clear();
        aliens.add(stationaryAlien);

        aliens.add(new Alien(startX(), startY()));
        controller.checkCollisionsWithSpaceShip();
        aliens.add(new Alien(startX(), startY()));
        controller.checkCollisionsWithSpaceShip();
        aliens.add(new Alien(startX(), startY()));
        controller.checkCollisionsWithSpaceShip();
        controller.tick();

        assertEquals(100, missile.getY());
        assertEquals(100, stationaryAlien.getY());
        assertEquals(GameState.GAME_OVER, controller.getGameState());
    }

    @Test
    void enterStartsGameAndRestartsGameOverWhileSpaceFiresOnlyDuringPlay() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        selectTestProfile(controller);

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());

        controller.handleKeyPressed(KeyEvent.VK_SPACE);

        assertEquals(1, missiles.size());

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.handleKeyPressed(KeyEvent.VK_SPACE);

        assertEquals(GameState.GAME_OVER, controller.getGameState());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(0, missiles.size());
        assertEquals(6, aliens.size());
    }

    @Test
    void gameOverRepeatOptionRestartsSameGame() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(
            spaceship, new ArrayList<>(), new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals(0, controller.getGameOverIndex());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(GameMode.SINGLE_PLAYER, controller.getCurrentMode());
    }

    @Test
    void gameOverNewGameOptionReturnsToModeSelect() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(
            spaceship, new ArrayList<>(), new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);

        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.MODE_SELECT, controller.getGameState());
    }

    @Test
    void enterDoesNotStartWithoutSelectedProfile() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.START_MENU, controller.getGameState());
        assertEquals("Create or select a profile first", controller.getProfileMenuState().message());
    }

    @Test
    void escapeFromStartMenuReturnsToModeSelect() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());

        controller.handleKeyPressed(KeyEvent.VK_ESCAPE);

        assertEquals(GameState.MODE_SELECT, controller.getGameState());
    }

    @Test
    void modeSelectConfirmingSinglePlayerOpensProfileMenu() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());
        controller.handleKeyPressed(KeyEvent.VK_ESCAPE);

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.START_MENU, controller.getGameState());
        assertEquals(GameMode.SINGLE_PLAYER, controller.getCurrentMode());
    }

    @Test
    void modeSelectChoosingTournamentEntersSetup() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());
        controller.handleKeyPressed(KeyEvent.VK_ESCAPE);

        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.TOURNAMENT_SETUP, controller.getGameState());
        assertEquals(GameMode.TOURNAMENT, controller.getCurrentMode());
        assertEquals(TournamentMenuState.Phase.PICK_COUNT, controller.getTournamentMenuState().setupPhase());
    }

    @Test
    void tournamentSetupCompletesToIntermissionForFirstPlayer() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());

        enterTournamentSetup(controller, 2, "Alice", "Bob");

        assertEquals(GameState.TOURNAMENT_INTERMISSION, controller.getGameState());
        assertEquals("Alice", controller.getTournamentMenuState().currentPlayerName());
        assertEquals(1, controller.getTournamentMenuState().currentPlayerNumber());
    }

    @Test
    void escapeDuringTournamentSetupReturnsToModeSelect() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());
        controller.handleKeyPressed(KeyEvent.VK_ESCAPE);
        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        controller.handleKeyPressed(KeyEvent.VK_ESCAPE);

        assertEquals(GameState.MODE_SELECT, controller.getGameState());
        assertEquals(GameMode.SINGLE_PLAYER, controller.getCurrentMode());
    }

    @Test
    void tournamentRunsEachPlayerThenShowsResults() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(
            spaceship, new ArrayList<>(), new ArrayList<>(), aliens, null, new Random(1), new SilentSoundPlayer()
        );
        enterTournamentSetup(controller, 2, "Alice", "Bob");

        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        assertEquals(GameState.PLAYING, controller.getGameState());

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        assertEquals(GameState.TOURNAMENT_INTERMISSION, controller.getGameState());
        assertEquals("Bob", controller.getTournamentMenuState().currentPlayerName());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        assertEquals(GameState.PLAYING, controller.getGameState());

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        assertEquals(GameState.TOURNAMENT_RESULTS, controller.getGameState());
        assertEquals(2, controller.getTournamentMenuState().standings().size());

        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        assertEquals(GameState.MODE_SELECT, controller.getGameState());
        assertEquals(GameMode.SINGLE_PLAYER, controller.getCurrentMode());
    }

    @Test
    void tournamentResultsRepeatRestartsWithSamePlayers() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(
            spaceship, new ArrayList<>(), new ArrayList<>(), aliens, null, new Random(1), new SilentSoundPlayer()
        );
        enterTournamentSetup(controller, 2, "Alice", "Bob");
        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);

        assertEquals(GameState.TOURNAMENT_RESULTS, controller.getGameState());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.TOURNAMENT_INTERMISSION, controller.getGameState());
        assertEquals(GameMode.TOURNAMENT, controller.getCurrentMode());
        assertEquals("Alice", controller.getTournamentMenuState().currentPlayerName());
        assertEquals(1, controller.getTournamentMenuState().currentPlayerNumber());
        assertTrue(controller.getTournamentMenuState().standings().isEmpty());
    }

    @Test
    void tournamentGameOverDoesNotUpdateProfiles() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        CountingProfileStore profileStore = new CountingProfileStore(List.of(new PlayerProfile("Player", 0)), false);
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            new ArrayList<>(),
            new ArrayList<>(),
            null,
            new Random(1),
            new SilentSoundPlayer(),
            profileStore
        );
        controller.replaceProfilesForTesting(profileStore.loadProfiles());

        enterTournamentSetup(controller, 2, "Alice", "Bob");
        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);

        assertEquals(GameState.TOURNAMENT_INTERMISSION, controller.getGameState());
        assertEquals(0, profileStore.saveCalls);
        assertFalse(controller.getProfileMenuState().newBestScore());
    }

    @Test
    void createsValidProfileFromStartMenuInputAndStartsAfterSecondEnter() {
        CountingProfileStore profileStore = new CountingProfileStore(List.of(), false);
        GameController controller = newController(new ArrayList<>(), new ArrayList<>(), profileStore);

        controller.handleKeyPressed(KeyEvent.VK_N);
        typeProfileName(controller, "Player 1");
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.START_MENU, controller.getGameState());
        assertEquals("Player 1", controller.getProfileMenuState().selectedProfileName());
        assertEquals(1, profileStore.saveCalls);
        assertEquals(List.of(new PlayerProfile("Player 1", 0)), profileStore.savedProfiles);

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
    }

    @Test
    void loadedProfilesSelectFirstProfileAndAllowStart() {
        CountingProfileStore profileStore = new CountingProfileStore(List.of(
            new PlayerProfile("Existing", 90),
            new PlayerProfile("Other", 20)
        ), false);
        GameController controller = newController(new ArrayList<>(), new ArrayList<>(), profileStore);

        controller.loadProfiles();

        assertEquals("Existing", controller.getProfileMenuState().selectedProfileName());
        assertEquals(90, controller.getProfileMenuState().selectedBestScore());
        assertEquals(2, controller.getProfileMenuState().profileCount());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
    }

    @Test
    void createdProfilePersistsAndLoadsForNextController() {
        ProfileStore profileStore = new ProfileStore(tempDir.resolve("profiles.tsv"));
        GameController firstController = newController(new ArrayList<>(), new ArrayList<>(), profileStore);

        firstController.handleKeyPressed(KeyEvent.VK_N);
        typeProfileName(firstController, "Persisted");
        firstController.handleKeyPressed(KeyEvent.VK_ENTER);

        GameController secondController = newController(new ArrayList<>(), new ArrayList<>(), profileStore);
        secondController.loadProfiles();

        assertEquals("Persisted", secondController.getProfileMenuState().selectedProfileName());
        assertEquals(0, secondController.getProfileMenuState().selectedBestScore());
        assertEquals(1, secondController.getProfileMenuState().profileCount());

        secondController.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, secondController.getGameState());
    }

    @Test
    void rejectsBlankAndDuplicateProfileNames() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());
        controller.replaceProfilesForTesting(List.of(new PlayerProfile("Player", 0)));

        controller.handleKeyPressed(KeyEvent.VK_N);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.START_MENU, controller.getGameState());
        assertTrue(controller.getProfileMenuState().inputMode());
        assertEquals("Enter a profile name", controller.getProfileMenuState().message());

        typeProfileName(controller, "player");
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.START_MENU, controller.getGameState());
        assertTrue(controller.getProfileMenuState().inputMode());
        assertEquals("Profile already exists", controller.getProfileMenuState().message());
    }

    @Test
    void leftAndRightSelectProfilesOnlyOnStartMenu() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        GameController controller = new GameController(spaceship, new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), null, new Random(), new SilentSoundPlayer());
        controller.replaceProfilesForTesting(List.of(
            new PlayerProfile("Alpha", 10),
            new PlayerProfile("Beta", 20)
        ));

        controller.handleKeyPressed(KeyEvent.VK_RIGHT);

        assertEquals("Beta", controller.getProfileMenuState().selectedProfileName());

        controller.handleKeyPressed(KeyEvent.VK_LEFT);

        assertEquals("Alpha", controller.getProfileMenuState().selectedProfileName());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.tick();

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertTrue(spaceship.getX() > startX());
        assertEquals("Alpha", controller.getProfileMenuState().selectedProfileName());
    }

    @Test
    void profileMenuStateExposesTopFiveProfilesByBestScoreWithNameTieBreak() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());
        controller.replaceProfilesForTesting(List.of(
            new PlayerProfile("Delta", 20),
            new PlayerProfile("Bravo", 50),
            new PlayerProfile("Charlie", 50),
            new PlayerProfile("Echo", 10),
            new PlayerProfile("Alpha", 90),
            new PlayerProfile("Foxtrot", 30)
        ));

        List<ProfileMenuState.LeaderboardEntry> topProfiles = controller.getProfileMenuState().topProfiles();

        assertEquals(5, topProfiles.size());
        assertEquals(new ProfileMenuState.LeaderboardEntry(1, "Alpha", 90), topProfiles.get(0));
        assertEquals(new ProfileMenuState.LeaderboardEntry(2, "Bravo", 50), topProfiles.get(1));
        assertEquals(new ProfileMenuState.LeaderboardEntry(3, "Charlie", 50), topProfiles.get(2));
        assertEquals(new ProfileMenuState.LeaderboardEntry(4, "Foxtrot", 30), topProfiles.get(3));
        assertEquals(new ProfileMenuState.LeaderboardEntry(5, "Delta", 20), topProfiles.get(4));
    }

    @Test
    void profileMenuStateTopProfilesAreImmutable() {
        GameController controller = newController(new ArrayList<>(), new ArrayList<>());
        controller.replaceProfilesForTesting(List.of(new PlayerProfile("Player", 10)));

        List<ProfileMenuState.LeaderboardEntry> topProfiles = controller.getProfileMenuState().topProfiles();

        assertThrowsUnsupportedOperation(() ->
            topProfiles.add(new ProfileMenuState.LeaderboardEntry(2, "Other", 5))
        );
    }

    @Test
    void gameOverUpdatesBestScoreOnlyWhenFinalScoreIsGreaterAndOnlyOnce() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        CountingProfileStore profileStore = new CountingProfileStore(List.of(new PlayerProfile("Player", 10)), false);
        GameController controller = new GameController(
            spaceship,
            missiles,
            new ArrayList<>(),
            aliens,
            new ArrayList<>(),
            new ArrayList<>(),
            null,
            new Random(1),
            new SilentSoundPlayer(),
            profileStore
        );
        controller.replaceProfilesForTesting(profileStore.loadProfiles());
        startPlaying(controller);
        aliens.clear();
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));
        aliens.add(new Alien(200, 100));
        controller.checkCollisionsWithMissile();
        missiles.add(new Missile(200, 100));
        controller.checkCollisionsWithMissile();

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.tick();

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals(1, profileStore.saveCalls);
        assertEquals(List.of(new PlayerProfile("Player", 30)), profileStore.savedProfiles);
        assertTrue(controller.getProfileMenuState().newBestScore());

        controller.tick();

        assertEquals(1, profileStore.saveCalls);
    }

    @Test
    void gameOverNewBestScoreRefreshesTopProfilesImmediately() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        CountingProfileStore profileStore = new CountingProfileStore(List.of(
            new PlayerProfile("Player", 0),
            new PlayerProfile("Ace", 80),
            new PlayerProfile("Blaze", 70),
            new PlayerProfile("Comet", 60),
            new PlayerProfile("Drift", 50),
            new PlayerProfile("Echo", 40)
        ), false);
        GameController controller = new GameController(
            spaceship,
            missiles,
            new ArrayList<>(),
            aliens,
            new ArrayList<>(),
            new ArrayList<>(),
            null,
            new Random(1),
            new SilentSoundPlayer(),
            profileStore
        );
        controller.replaceProfilesForTesting(profileStore.loadProfiles());
        startPlaying(controller);
        aliens.clear();
        for (int index = 0; index < 9; index++) {
            int coordinate = 80 + index * 40;
            missiles.add(new Missile(coordinate, 100));
            aliens.add(new Alien(coordinate, 100, 0));
        }
        controller.checkCollisionsWithMissile();

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals(90, controller.getProfileMenuState().selectedBestScore());
        assertEquals(
            new ProfileMenuState.LeaderboardEntry(1, "Player", 90),
            controller.getProfileMenuState().topProfiles().getFirst()
        );
    }

    private void assertThrowsUnsupportedOperation(Runnable action) {
        try {
            action.run();
        } catch (UnsupportedOperationException exception) {
            return;
        }
        throw new AssertionError("Expected UnsupportedOperationException");
    }

    @Test
    void gameOverDoesNotUpdateBestScoreOnEqualOrLowerScore() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        CountingProfileStore profileStore = new CountingProfileStore(List.of(new PlayerProfile("Player", 10)), false);
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            new ArrayList<>(),
            new ArrayList<>(),
            null,
            new Random(1),
            new SilentSoundPlayer(),
            profileStore
        );
        controller.replaceProfilesForTesting(profileStore.loadProfiles());
        startPlaying(controller);

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals(0, profileStore.saveCalls);
        assertEquals(10, controller.getProfileMenuState().selectedBestScore());
        assertFalse(controller.getProfileMenuState().newBestScore());
    }

    @Test
    void saveFailureDoesNotPreventGameOverOrRestart() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        CountingProfileStore profileStore = new CountingProfileStore(List.of(new PlayerProfile("Player", 0)), true);
        GameController controller = new GameController(
            spaceship,
            missiles,
            new ArrayList<>(),
            aliens,
            new ArrayList<>(),
            new ArrayList<>(),
            null,
            new Random(1),
            new SilentSoundPlayer(),
            profileStore
        );
        controller.replaceProfilesForTesting(profileStore.loadProfiles());
        startPlaying(controller);
        aliens.clear();
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));
        aliens.add(new Alien(200, 100));
        controller.checkCollisionsWithMissile();
        missiles.add(new Missile(200, 100));
        controller.checkCollisionsWithMissile();

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertTrue(controller.getProfileMenuState().saveFailed());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
    }

    @Test
    void pTogglesPauseAndResumeWhileOtherPausedKeysAreIgnored() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        CountingSoundPlayer soundPlayer = new CountingSoundPlayer();
        GameController controller = new GameController(
            spaceship,
            missiles,
            new ArrayList<>(),
            aliens,
            null,
            new Random(1),
            soundPlayer
        );
        startPlaying(controller);
        aliens.clear();

        controller.handleKeyPressed(KeyEvent.VK_P);

        assertEquals(GameState.PAUSED, controller.getGameState());
        assertEquals(1, soundPlayer.stopBackgroundMusicCalls);

        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        controller.handleKeyPressed(KeyEvent.VK_SPACE);
        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.tick();

        assertEquals(GameState.PAUSED, controller.getGameState());
        assertEquals(0, missiles.size());
        assertEquals(startX(), spaceship.getX());

        controller.handleKeyPressed(KeyEvent.VK_P);

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(2, soundPlayer.startBackgroundMusicCalls);
    }

    @Test
    void pausingClearsHeldInputAndFireCooldownBeforeResume() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);
        aliens.clear();
        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.handleKeyPressed(KeyEvent.VK_SPACE);

        assertEquals(1, missiles.size());
        assertEquals(14, controller.getPlayerFireCooldownTicks());

        controller.handleKeyPressed(KeyEvent.VK_P);

        assertEquals(GameState.PAUSED, controller.getGameState());
        assertEquals(0, controller.getPlayerFireCooldownTicks());

        controller.handleKeyPressed(KeyEvent.VK_P);
        controller.tick();

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(startX(), spaceship.getX());
        assertEquals(1, missiles.size());
    }

    @Test
    void pausedTicksDoNotAdvanceObjectsOrGameplayTimers() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Missile> missiles = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<AlienExplosion> explosions = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            missiles,
            alienMissiles,
            aliens,
            explosions,
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        missiles.clear();
        alienMissiles.clear();
        explosions.clear();
        powerUps.clear();
        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, startX(), startY()));
        controller.checkCollisionsWithPowerUp();
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100, 0));
        controller.checkCollisionsWithMissile();
        missiles.add(new Missile(200, 100));
        aliens.add(new Alien(200, 100, 0));
        controller.checkCollisionsWithMissile();
        Missile movingMissile = new Missile(300, 300);
        AlienMissile movingAlienMissile = new AlienMissile(400, 300);
        Alien movingAlien = new Alien(500, 100, 1);
        PowerUp fallingPowerUp = new PowerUp(PowerUpType.RAPID_FIRE, 600, 100);
        missiles.add(movingMissile);
        alienMissiles.add(movingAlienMissile);
        aliens.add(movingAlien);
        powerUps.add(fallingPowerUp);
        explosions.add(new AlienExplosion(250, 250));
        int waveMessageTicks = controller.getWaveMessageTicks();
        int rapidFireTicks = controller.getRapidFireTicks();
        int comboTicks = controller.getComboTicks();
        int explosionCount = explosions.size();

        controller.handleKeyPressed(KeyEvent.VK_P);
        controller.tick();
        controller.tick();

        assertEquals(GameState.PAUSED, controller.getGameState());
        assertEquals(300, movingMissile.getY());
        assertEquals(300, movingAlienMissile.getY());
        assertEquals(100, movingAlien.getY());
        assertEquals(100, fallingPowerUp.getY());
        assertEquals(explosionCount, explosions.size());
        assertEquals(waveMessageTicks, controller.getWaveMessageTicks());
        assertEquals(rapidFireTicks, controller.getRapidFireTicks());
        assertEquals(2, controller.getComboMultiplier());
        assertEquals(comboTicks, controller.getComboTicks());
        assertEquals(0, controller.getPlayerFireCooldownTicks());
    }

    @Test
    void holdingSpaceAutoFiresWithCooldown() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);
        aliens.clear();

        controller.handleKeyPressed(KeyEvent.VK_SPACE);

        assertEquals(1, missiles.size());

        for (int tick = 0; tick < 13; tick++) {
            controller.tick();
        }

        assertEquals(1, missiles.size());

        controller.tick();

        assertEquals(2, missiles.size());
    }

    @Test
    void restartResetsSessionStateAndPressedMovementKeys() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);
        aliens.clear();
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));
        controller.checkCollisionsWithMissile();
        controller.handleKeyPressed(KeyEvent.VK_RIGHT);

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        controller.tick();

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(0, controller.getScore());
        assertEquals(1, controller.getWave());
        assertEquals(3, controller.getLives());
        assertEquals(6, aliens.size());
        assertEquals(0, missiles.size());
        assertEquals(startX(), spaceship.getX());
    }

    @Test
    void restartDoesNotAutoFireHeldSpaceAndAllowsImmediateFreshShot() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);

        controller.handleKeyPressed(KeyEvent.VK_SPACE);

        assertEquals(1, missiles.size());

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        controller.tick();

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(0, missiles.size());

        controller.handleKeyPressed(KeyEvent.VK_SPACE);

        assertEquals(1, missiles.size());
    }

    @Test
    void restartMovesSpaceshipToStartPosition() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);

        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.handleKeyPressed(KeyEvent.VK_UP);
        controller.tick();
        controller.handleKeyReleased(KeyEvent.VK_RIGHT);
        controller.handleKeyReleased(KeyEvent.VK_UP);

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals((GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE) / 2, spaceship.getX());
        assertEquals(
            GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE - GameConstants.SPACESHIP_START_BOTTOM_MARGIN,
            spaceship.getY()
        );
    }

    @Test
    void restartClearsProjectilesAndSpawnsFreshWave() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<AlienExplosion> explosions = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            missiles,
            alienMissiles,
            aliens,
            explosions,
            new ArrayList<>(),
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        missiles.add(new Missile(100, 100));
        alienMissiles.add(new AlienMissile(100, 100));
        explosions.add(new AlienExplosion(120, 120));

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(0, missiles.size());
        assertEquals(0, alienMissiles.size());
        assertEquals(0, explosions.size());
        assertEquals(6, aliens.size());
    }

    @Test
    void restartClearsHitFeedbackAndRestoresDefaultGameOverTitle() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);
        aliens.clear();
        aliens.add(new Alien(startX(), startY()));
        controller.checkCollisionsWithSpaceShip();
        aliens.add(new Alien(100, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE));
        controller.tick();

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertFalse(controller.isHitFeedbackActive());
        assertEquals("GAME OVER", controller.getGameOverTitle());
    }

    @Test
    void missileAlienCollisionAfterAdvancingToWaveTwoAddsWaveTwoScore() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);
        aliens.clear();
        controller.tick();
        aliens.clear();
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));

        controller.checkCollisionsWithMissile();

        assertEquals(2, controller.getWave());
        assertEquals(20, controller.getScore());
    }

    @Test
    void alienMissileCollisionRemovesOneLifeAndProjectile() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, alienMissiles, aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);
        AlienMissile alienMissile = new AlienMissile(startX(), startY());
        alienMissiles.add(alienMissile);

        controller.checkCollisionsWithAlienMissile();

        assertEquals(2, controller.getLives());
        assertEquals(0, alienMissiles.size());
        assertEquals(GameState.PLAYING, controller.getGameState());
        assertTrue(controller.isHitFeedbackActive());
    }

    @Test
    void thirdAlienMissileCollisionEntersGameOver() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, alienMissiles, aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);

        alienMissiles.add(new AlienMissile(startX(), startY()));
        controller.checkCollisionsWithAlienMissile();
        alienMissiles.add(new AlienMissile(startX(), startY()));
        controller.checkCollisionsWithAlienMissile();
        alienMissiles.add(new AlienMissile(startX(), startY()));
        controller.checkCollisionsWithAlienMissile();

        assertEquals(0, controller.getLives());
        assertEquals(GameState.GAME_OVER, controller.getGameState());
    }

    @Test
    void cleanupRemovesAlienMissilesBelowPanel() {
        List<Missile> missiles = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        AlienMissile offscreen = new AlienMissile(100, GameConstants.PANEL_HEIGHT + 1);
        AlienMissile visible = new AlienMissile(100, GameConstants.PANEL_HEIGHT);
        alienMissiles.add(offscreen);
        alienMissiles.add(visible);
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(
            new Spaceship(500, 680),
            missiles,
            alienMissiles,
            aliens,
            null, new Random(), new SilentSoundPlayer()
        );

        controller.cleanupOffscreenObjects();

        assertEquals(1, alienMissiles.size());
        assertSame(visible, alienMissiles.getFirst());
    }

    @Test
    void alienFireRespectsActiveProjectileCap() {
        List<Missile> missiles = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        aliens.add(new Alien(100, 100));
        GameController controller = new GameController(
            new Spaceship(500, 680),
            missiles,
            alienMissiles,
            aliens,
            null,
            new AlwaysFireRandom(),
            new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        aliens.add(new Alien(100, 100));

        for (int count = 0; count < GameController.MAX_ALIEN_MISSILES + 3; count++) {
            controller.fireAlienMissileIfReady();
        }

        assertEquals(GameController.MAX_ALIEN_MISSILES, alienMissiles.size());
    }

    @Test
    void specialAlienHasHigherWeightedChanceToBeSelectedAsShooter() {
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        Alien standardAlien = new Alien(100, 100, 0);
        Alien specialAlien = Alien.special(200, 100, 0);
        aliens.add(standardAlien);
        aliens.add(specialAlien);
        GameController controller = new GameController(
            new Spaceship(500, 680),
            new ArrayList<>(),
            alienMissiles,
            aliens,
            null,
            new ScriptedRandom(new double[] { 0.0 }, new int[] { 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 }),
            new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        aliens.add(standardAlien);
        aliens.add(specialAlien);

        controller.fireAlienMissileIfReady();

        assertEquals(1, alienMissiles.size());
        assertEquals(specialAlien.getX(), alienMissiles.getFirst().getX());
        assertEquals(specialAlien.getY() + GameConstants.COMPONENT_SIZE, alienMissiles.getFirst().getY());
    }

    @Test
    void specialAlienMovementStaysInsidePanelDuringTick() {
        List<Alien> aliens = new ArrayList<>();
        Alien specialAlien = Alien.special(GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE, 100, 0);
        aliens.add(specialAlien);
        GameController controller = new GameController(
            new Spaceship(500, 680),
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            null,
            new ScriptedRandom(new double[] { 0.0, 1.0 }, new int[] { 0 }),
            new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        aliens.add(specialAlien);

        controller.tick();

        assertTrue(specialAlien.getX() >= 0);
        assertTrue(specialAlien.getX() <= GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE);
    }

    @Test
    void specialAlienReversesInsteadOfOverlappingAnotherAlien() {
        List<Alien> aliens = new ArrayList<>();
        Alien specialAlien = Alien.special(100, 100, 0);
        Alien blockingAlien = new Alien(100 + GameConstants.COMPONENT_SIZE, 100, 0);
        aliens.add(specialAlien);
        aliens.add(blockingAlien);
        GameController controller = new GameController(
            new Spaceship(500, 680),
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            null,
            new ScriptedRandom(new double[] { 1.0, 1.0 }, new int[] { 0 }),
            new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        aliens.add(specialAlien);
        aliens.add(blockingAlien);

        controller.tick();

        assertEquals(100, specialAlien.getX());
        controller.tick();
        assertTrue(specialAlien.getX() < 100);
    }

    @Test
    void specialAlienSeparatesWhenCatchingUpFromAbove() {
        List<Alien> aliens = new ArrayList<>();
        Alien specialAlien = Alien.special(100, 58, 5);
        Alien blockingAlien = new Alien(100, 100, 0);
        aliens.add(specialAlien);
        aliens.add(blockingAlien);
        GameController controller = new GameController(
            new Spaceship(500, 680),
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            null,
            new ScriptedRandom(new double[] { 1.0, 1.0 }, new int[] { 0 }),
            new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        aliens.add(specialAlien);
        aliens.add(blockingAlien);

        controller.tick();

        assertTrue(specialAlien.getY() + GameConstants.COMPONENT_SIZE <= blockingAlien.getY());
        assertTrue(Math.abs(specialAlien.getX() - blockingAlien.getX()) >= GameConstants.COMPONENT_SIZE);
    }

    @Test
    void playingTickCreatesAtMostOneAlienMissile() {
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        aliens.add(new Alien(100, 100));
        aliens.add(Alien.special(200, 100, 0));
        GameController controller = new GameController(
            new Spaceship(500, 680),
            new ArrayList<>(),
            alienMissiles,
            aliens,
            null,
            new AlwaysFireRandom(),
            new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        aliens.add(new Alien(100, 100));
        aliens.add(Alien.special(200, 100, 0));

        controller.tick();

        assertEquals(1, alienMissiles.size());
    }

    @Test
    void restartClearsAlienMissiles() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Missile> missiles = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, alienMissiles, aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);
        alienMissiles.add(new AlienMissile(500, 680));

        aliens.clear();
        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(0, alienMissiles.size());
        assertEquals(6, aliens.size());
    }

    @Test
    void restartReturnsToWaveOneCompositionWithoutSpecialAlien() {
        Spaceship spaceship = new Spaceship(500, 680);
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            null,
            new Random(1),
            new SilentSoundPlayer()
        );
        startPlaying(controller);

        aliens.clear();
        controller.tick();
        assertEquals(2, controller.getWave());
        assertEquals(1, aliens.stream().filter(alien -> alien.getType() == AlienType.SPECIAL).count());

        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(1, controller.getWave());
        assertEquals(6, aliens.size());
        assertEquals(0, aliens.stream().filter(alien -> alien.getType() == AlienType.SPECIAL).count());
    }

    @Test
    void resolvedAlienKillCreatesRapidFireDropOnSuccessfulRoll() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        missiles.add(new Missile(100, 120));
        aliens.add(new Alien(100, 120));
        GameController controller = new GameController(
            new Spaceship(500, 600),
            missiles,
            new ArrayList<>(),
            aliens,
            powerUps,
            null,
            new AlwaysFireRandom(),
            new SilentSoundPlayer()
        );

        controller.checkCollisionsWithMissile();

        assertEquals(1, powerUps.size());
        assertEquals(100, powerUps.getFirst().getX());
        assertEquals(120, powerUps.getFirst().getY());
    }

    @Test
    void failedDropRollCreatesNoPowerUpAndResolvedKillRollsOnce() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        missiles.add(new Missile(100, 120));
        missiles.add(new Missile(100, 120));
        aliens.add(new Alien(100, 120));
        CountingDropRandom random = new CountingDropRandom(0.5);
        GameController controller = new GameController(
            new Spaceship(500, 600),
            missiles,
            new ArrayList<>(),
            aliens,
            powerUps,
            null,
            random,
            new SilentSoundPlayer()
        );

        controller.checkCollisionsWithMissile();

        assertEquals(0, powerUps.size());
        assertEquals(1, random.doubleCalls);
    }

    @Test
    void successfulDropRollUsesWeightedTypeSelection() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        missiles.add(new Missile(100, 120));
        aliens.add(new Alien(100, 120));
        GameController controller = new GameController(
            new Spaceship(500, 600),
            missiles,
            new ArrayList<>(),
            aliens,
            powerUps,
            null,
            new ScriptedRandom(new double[] { 0.0 }, new int[] { 4 }),
            new SilentSoundPlayer()
        );

        controller.checkCollisionsWithMissile();

        assertEquals(1, powerUps.size());
        assertEquals(PowerUpType.EXTRA_LIFE, powerUps.getFirst().getType());
    }

    @Test
    void rapidFirePowerUpsMoveCleanUpAndActivateOnCollection() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        PowerUp falling = new PowerUp(PowerUpType.RAPID_FIRE, 100, 100);
        PowerUp offscreen = new PowerUp(PowerUpType.RAPID_FIRE, 100, GameConstants.PANEL_HEIGHT + 1);
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        powerUps.add(falling);
        powerUps.add(offscreen);

        controller.tick();

        assertEquals(103, falling.getY());
        assertEquals(1, powerUps.size());

        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();

        assertTrue(controller.isRapidFireActive());
        assertEquals(GameSession.RAPID_FIRE_DURATION_TICKS, controller.getRapidFireTicks());
    }

    @Test
    void extraLifeCollectionRespectsLifeCap() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            new ArrayList<>(),
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);

        powerUps.add(new PowerUp(PowerUpType.EXTRA_LIFE, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();
        powerUps.add(new PowerUp(PowerUpType.EXTRA_LIFE, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();
        powerUps.add(new PowerUp(PowerUpType.EXTRA_LIFE, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();

        assertEquals(5, controller.getLives());
    }

    @Test
    void shieldBlocksExactlyOneAlienMissileHit() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        CountingSoundPlayer soundPlayer = new CountingSoundPlayer();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            alienMissiles,
            new ArrayList<>(),
            powerUps,
            null,
            new Random(1),
            soundPlayer
        );
        startPlaying(controller);
        powerUps.add(new PowerUp(PowerUpType.SHIELD, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();

        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();

        assertTrue(alienMissiles.isEmpty());
        assertFalse(controller.isShieldActive());
        assertEquals(3, controller.getLives());
        assertEquals(0, soundPlayer.playLifeLossCalls);

        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();

        assertEquals(2, controller.getLives());
        assertEquals(1, soundPlayer.playLifeLossCalls);
    }

    @Test
    void shieldBlocksOneShipAlienCollisionButNotAlienInvasion() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        CountingSoundPlayer soundPlayer = new CountingSoundPlayer();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            powerUps,
            null,
            new Random(1),
            soundPlayer
        );
        startPlaying(controller);
        aliens.clear();
        powerUps.add(new PowerUp(PowerUpType.SHIELD, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();
        aliens.add(new Alien(spaceship.getX(), spaceship.getY()));

        controller.checkCollisionsWithSpaceShip();

        assertEquals(3, controller.getLives());
        assertFalse(controller.isShieldActive());
        assertTrue(aliens.isEmpty());
        assertEquals(0, soundPlayer.playLifeLossCalls);

        powerUps.add(new PowerUp(PowerUpType.SHIELD, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();
        aliens.add(new Alien(100, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE));

        controller.tick();

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals(0, soundPlayer.playLifeLossCalls);
    }

    @Test
    void alienMissileHitPlaysLifeLossSound() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<AlienMissile> alienMissiles = new ArrayList<>();
        CountingSoundPlayer soundPlayer = new CountingSoundPlayer();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            alienMissiles,
            new ArrayList<>(),
            null,
            new Random(1),
            soundPlayer
        );
        startPlaying(controller);

        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();

        assertEquals(2, controller.getLives());
        assertEquals(1, soundPlayer.playLifeLossCalls);
    }

    @Test
    void shipAlienCollisionPlaysLifeLossSound() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        CountingSoundPlayer soundPlayer = new CountingSoundPlayer();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            null,
            new Random(1),
            soundPlayer
        );
        startPlaying(controller);
        aliens.clear();
        aliens.add(new Alien(spaceship.getX(), spaceship.getY()));

        controller.checkCollisionsWithSpaceShip();

        assertEquals(2, controller.getLives());
        assertEquals(1, soundPlayer.playLifeLossCalls);
    }

    @Test
    void speedBoostChangesMovementOnlyWhileActive() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            new ArrayList<>(),
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        powerUps.add(new PowerUp(PowerUpType.SPEED_BOOST, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();

        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.tick();
        int boostedX = spaceship.getX();
        controller.handleKeyReleased(KeyEvent.VK_RIGHT);

        for (int tick = 0; tick < GameRules.speedBoostDurationTicks(); tick++) {
            controller.tick();
        }

        int normalDeltaStart = spaceship.getX();
        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.tick();
        controller.handleKeyReleased(KeyEvent.VK_RIGHT);

        assertEquals(startX() + GameRules.speedBoostMoveStep(), boostedX);
        assertFalse(controller.isSpeedBoostActive());
        assertEquals(Spaceship.defaultMoveStep(), spaceship.getX() - normalDeltaStart);
    }

    @Test
    void speedBoostMovementStillClampsToBoardBounds() {
        Spaceship spaceship = new Spaceship(
            GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE - 2,
            startY()
        );
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            new ArrayList<>(),
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        spaceship.moveTo(GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE - 2, startY());
        powerUps.add(new PowerUp(PowerUpType.SPEED_BOOST, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();

        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.tick();
        controller.handleKeyReleased(KeyEvent.VK_RIGHT);

        assertEquals(GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE, spaceship.getX());
    }

    @Test
    void speedBoostAndShieldResetOnRestartAndDoNotTickOutsidePlaying() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        powerUps.add(new PowerUp(PowerUpType.SHIELD, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();
        powerUps.add(new PowerUp(PowerUpType.SPEED_BOOST, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();
        int speedBoostTicksAtStart = controller.getSpeedBoostTicks();

        aliens.add(new Alien(100, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE));
        controller.tick();

        assertEquals(speedBoostTicksAtStart - 1, controller.getSpeedBoostTicks());
        assertTrue(controller.isShieldActive());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertFalse(controller.isShieldActive());
        assertFalse(controller.isSpeedBoostActive());
        assertEquals(0, powerUps.size());
    }

    @Test
    void wavesOneToFourUseNormalCompositionAndWaveFiveSpawnsSingleBoss() {
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(
            new Spaceship(startX(), startY()),
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            null,
            new FixedIntRandom(0),
            new SilentSoundPlayer()
        );
        startPlaying(controller);

        assertEquals(1, controller.getWave());
        assertEquals(6, aliens.size());
        assertEquals(0, aliens.stream().filter(Alien::isBoss).count());

        aliens.clear();
        controller.tick();
        assertEquals(2, controller.getWave());
        assertEquals(6, aliens.size());
        assertEquals(1, aliens.stream().filter(Alien::isSpecial).count());
        assertEquals(0, aliens.stream().filter(Alien::isBoss).count());

        aliens.clear();
        controller.tick();
        assertEquals(3, controller.getWave());
        assertEquals(6, aliens.size());
        assertEquals(0, aliens.stream().filter(Alien::isSpecial).count());

        aliens.clear();
        controller.tick();
        assertEquals(4, controller.getWave());
        assertEquals(6, aliens.size());
        assertEquals(1, aliens.stream().filter(Alien::isSpecial).count());

        aliens.clear();
        controller.tick();
        assertEquals(5, controller.getWave());
        assertEquals(1, aliens.size());
        assertTrue(aliens.getFirst().isBoss());
    }

    @Test
    void bossNeedsTwentyHitsAndIsRemovedOnlyOnLethalHit() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        Alien boss = Alien.boss(200, GameRules.bossTopLaneY());
        aliens.add(boss);
        GameController controller = newController(missiles, aliens);

        for (int hit = 0; hit < GameRules.bossHealth() - 1; hit++) {
            missiles.clear();
            missiles.add(new Missile(boss.getX(), boss.getY()));
            controller.checkCollisionsWithMissile();
            assertEquals(1, aliens.size());
            assertSame(boss, aliens.getFirst());
        }

        missiles.clear();
        missiles.add(new Missile(boss.getX(), boss.getY()));
        controller.checkCollisionsWithMissile();

        assertTrue(aliens.isEmpty());
    }

    @Test
    void bossDoesNotTriggerAlienInvasionGameOver() {
        List<Alien> aliens = new ArrayList<>();
        aliens.add(Alien.boss(200, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE));
        GameController controller = new GameController(
            new Spaceship(startX(), startY()),
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        aliens.add(Alien.boss(200, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE));

        controller.tick();

        assertEquals(GameState.PLAYING, controller.getGameState());
    }

    @Test
    void defeatingWaveFiveBossAwardsBonusSpawnsGuaranteedRewardAndAdvancesToWaveSix() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            new Spaceship(startX(), startY()),
            missiles,
            new ArrayList<>(),
            aliens,
            new ArrayList<>(),
            powerUps,
            null,
            new FixedIntRandom(0),
            new SilentSoundPlayer()
        );
        startPlaying(controller);

        for (int wave = 1; wave < 5; wave++) {
            aliens.clear();
            controller.tick();
        }

        Alien boss = aliens.getFirst();
        assertTrue(boss.isBoss());
        for (int hit = 0; hit < GameRules.bossHealth(); hit++) {
            missiles.add(new Missile(boss.getX(), boss.getY()));
        }

        controller.checkCollisionsWithMissile();

        assertEquals(5 * 10 + GameRules.bossScoreBonus(), controller.getScore());
        assertEquals(1, powerUps.size());
        assertEquals(PowerUpType.EXTRA_LIFE, powerUps.getFirst().getType());
        assertTrue(aliens.isEmpty());

        controller.tick();

        assertEquals(6, controller.getWave());
        assertEquals(6, aliens.size());
        assertEquals(0, aliens.stream().filter(Alien::isBoss).count());
    }

    @Test
    void bossFireCreatesThreeMissilesWhenUnderCap() {
        List<Alien> aliens = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        Alien boss = Alien.boss(200, GameRules.bossTopLaneY());
        aliens.add(boss);
        GameController controller = new GameController(
            new Spaceship(startX(), startY()),
            new ArrayList<>(),
            alienMissiles,
            aliens,
            null,
            new AlwaysFireRandom(),
            new SilentSoundPlayer()
        );

        controller.fireAlienMissileIfReady();

        assertEquals(3, alienMissiles.size());
    }

    @Test
    void bossBurstRespectsMissileCapAndStaysInsideBoard() {
        List<Alien> aliens = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        Alien boss = Alien.boss(0, GameRules.bossTopLaneY());
        aliens.add(boss);
        alienMissiles.add(new AlienMissile(10, 10));
        alienMissiles.add(new AlienMissile(20, 10));
        alienMissiles.add(new AlienMissile(30, 10));
        alienMissiles.add(new AlienMissile(40, 10));
        GameController controller = new GameController(
            new Spaceship(startX(), startY()),
            new ArrayList<>(),
            alienMissiles,
            aliens,
            null,
            new AlwaysFireRandom(),
            new SilentSoundPlayer()
        );

        controller.fireAlienMissileIfReady();

        assertEquals(GameController.MAX_ALIEN_MISSILES, alienMissiles.size());
        AlienMissile newestMissile = alienMissiles.getLast();
        assertTrue(newestMissile.getX() >= 0);
        assertTrue(newestMissile.getX() <= GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE);
    }

    @Test
    void bossBurstMissilesUseNormalMovementAndCleanup() {
        List<Alien> aliens = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        Alien boss = Alien.boss(200, GameRules.bossTopLaneY());
        aliens.add(boss);
        GameController controller = new GameController(
            new Spaceship(startX(), startY()),
            new ArrayList<>(),
            alienMissiles,
            aliens,
            null,
            new AlwaysFireRandom(),
            new SilentSoundPlayer()
        );

        controller.fireAlienMissileIfReady();
        int startMissileY = alienMissiles.getFirst().getY();

        alienMissiles.forEach(AlienMissile::move);
        alienMissiles.add(new AlienMissile(100, GameConstants.PANEL_HEIGHT + 1));
        controller.cleanupOffscreenObjects();

        assertTrue(alienMissiles.stream().allMatch(missile -> missile.getY() > startMissileY));
        assertEquals(3, alienMissiles.size());
    }

    @Test
    void shieldBlocksOneBossBurstHitAndLaterBurstHitRemovesLife() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            alienMissiles,
            new ArrayList<>(),
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        powerUps.add(new PowerUp(PowerUpType.SHIELD, spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithPowerUp();

        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();
        assertEquals(3, controller.getLives());
        assertFalse(controller.isShieldActive());

        controller.checkCollisionsWithAlienMissile();
        assertEquals(2, controller.getLives());
    }

    @Test
    void bossProjectileGameOverUpdatesProfileBestScoreOnlyOnce() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        List<AlienMissile> alienMissiles = new ArrayList<>();
        List<Missile> missiles = new ArrayList<>();
        CountingProfileStore profileStore = new CountingProfileStore(List.of(new PlayerProfile("Player", 0)), false);
        GameController controller = new GameController(
            spaceship,
            missiles,
            alienMissiles,
            aliens,
            new ArrayList<>(),
            new ArrayList<>(),
            null,
            new Random(1),
            new SilentSoundPlayer(),
            profileStore
        );
        controller.replaceProfilesForTesting(profileStore.loadProfiles());
        startPlaying(controller);
        aliens.clear();
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));
        controller.checkCollisionsWithMissile();
        aliens.clear();
        aliens.add(Alien.boss(200, GameRules.bossTopLaneY()));

        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();
        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();
        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals(1, profileStore.saveCalls);
        assertEquals(List.of(new PlayerProfile("Player", 10)), profileStore.savedProfiles);

        controller.tick();

        assertEquals(1, profileStore.saveCalls);
    }

    @Test
    void lastLifeHitStillPlaysLifeLossSoundBeforeGameOver() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<AlienMissile> alienMissiles = new ArrayList<>();
        CountingProfileStore profileStore = new CountingProfileStore(List.of(new PlayerProfile("Player", 0)), false);
        CountingSoundPlayer soundPlayer = new CountingSoundPlayer();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            alienMissiles,
            new ArrayList<>(),
            new ArrayList<>(),
            new ArrayList<>(),
            null,
            new Random(1),
            soundPlayer,
            profileStore
        );
        controller.replaceProfilesForTesting(profileStore.loadProfiles());
        startPlaying(controller);

        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();
        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();
        alienMissiles.add(new AlienMissile(spaceship.getX(), spaceship.getY()));
        controller.checkCollisionsWithAlienMissile();

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals(0, controller.getLives());
        assertEquals(3, soundPlayer.playLifeLossCalls);
    }

    @Test
    void collectingAgainRefreshesRapidFireDuration() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            new ArrayList<>(),
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, startX(), startY()));
        controller.checkCollisionsWithPowerUp();
        controller.tick();
        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, startX(), startY()));

        controller.checkCollisionsWithPowerUp();

        assertEquals(GameSession.RAPID_FIRE_DURATION_TICKS, controller.getRapidFireTicks());
    }

    @Test
    void heldSpaceUsesRapidFireCooldownThenReturnsToNormalAfterExpiration() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Missile> missiles = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            missiles,
            new ArrayList<>(),
            aliens,
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        aliens.clear();
        aliens.add(new Alien(50, 100, 0));
        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, startX(), startY()));
        controller.checkCollisionsWithPowerUp();

        controller.handleKeyPressed(KeyEvent.VK_SPACE);
        assertEquals(7, controller.getPlayerFireCooldownTicks());

        for (int tick = 0; tick < GameSession.RAPID_FIRE_DURATION_TICKS; tick++) {
            controller.tick();
        }
        controller.handleKeyReleased(KeyEvent.VK_SPACE);
        for (int tick = 0; tick < 10; tick++) {
            controller.tick();
        }

        controller.handleKeyPressed(KeyEvent.VK_SPACE);

        assertEquals(14, controller.getPlayerFireCooldownTicks());
    }

    @Test
    void rapidFireSurvivesWaveAdvanceButLifeLossAndRestartClearItAndDrops() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, startX(), startY()));
        controller.checkCollisionsWithPowerUp();
        aliens.clear();
        aliens.clear();
        controller.tick();

        assertTrue(controller.isRapidFireActive());
        assertEquals(2, controller.getWave());

        aliens.add(new Alien(startX(), startY()));
        controller.checkCollisionsWithSpaceShip();

        assertFalse(controller.isRapidFireActive());

        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, startX(), startY()));
        controller.checkCollisionsWithPowerUp();
        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, 100, 100));
        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertFalse(controller.isRapidFireActive());
        assertEquals(0, powerUps.size());
    }

    @Test
    void collectingRapidFireDoesNotShortenCurrentNormalCooldown() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            new ArrayList<>(),
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        controller.handleKeyPressed(KeyEvent.VK_SPACE);
        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, startX(), startY()));

        controller.checkCollisionsWithPowerUp();

        assertTrue(controller.isRapidFireActive());
        assertEquals(14, controller.getPlayerFireCooldownTicks());
    }

    @Test
    void rapidFireTimerDoesNotAdvanceOutsidePlaying() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            new ArrayList<>(),
            new ArrayList<>(),
            aliens,
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, startX(), startY()));
        controller.checkCollisionsWithPowerUp();
        enterGameOverBySpaceshipCollisions(controller, aliens, spaceship);
        int ticksAtGameOver = controller.getRapidFireTicks();

        controller.tick();

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals(ticksAtGameOver, controller.getRapidFireTicks());
    }

    @Test
    void consecutiveKillTicksIncreaseComboAndRefreshTimer() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);
        aliens.clear();
        aliens.add(new Alien(100, 100, 0));
        aliens.add(new Alien(500, 100, 0));
        missiles.add(new Missile(100, 100));

        controller.checkCollisionsWithMissile();
        controller.tick();

        assertEquals(1, controller.getComboMultiplier());
        assertEquals(GameSession.COMBO_DURATION_TICKS - 1, controller.getComboTicks());

        missiles.add(new Missile(500, 100));
        aliens.add(new Alien(800, 100, 0));
        controller.checkCollisionsWithMissile();

        assertEquals(2, controller.getComboMultiplier());
        assertEquals(GameSession.COMBO_DURATION_TICKS, controller.getComboTicks());
        assertEquals(30, controller.getScore());
    }

    @Test
    void sameTickMultiKillAdvancesComboOnceAndUsesSharedMultiplier() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));
        aliens.add(new Alien(900, 100));
        controller.checkCollisionsWithMissile();

        missiles.add(new Missile(200, 100));
        missiles.add(new Missile(300, 100));
        aliens.add(new Alien(200, 100));
        aliens.add(new Alien(300, 100));

        controller.checkCollisionsWithMissile();

        assertEquals(2, controller.getComboMultiplier());
        assertEquals(50, controller.getScore());
    }

    @Test
    void comboExpiresDuringPlayingTicksAndNextKillRestartsAtOne() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);
        aliens.clear();
        aliens.add(new Alien(100, 100, 0));
        aliens.add(new Alien(500, 100, 0));
        missiles.add(new Missile(100, 100));
        controller.checkCollisionsWithMissile();

        for (int tick = 0; tick < GameSession.COMBO_DURATION_TICKS; tick++) {
            controller.tick();
        }

        assertEquals(1, controller.getComboMultiplier());
        assertEquals(0, controller.getComboTicks());

        missiles.add(new Missile(500, 100));
        controller.checkCollisionsWithMissile();

        assertEquals(1, controller.getComboMultiplier());
        assertEquals(20, controller.getScore());
    }

    @Test
    void missedShotDoesNotDirectlyResetCombo() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));
        aliens.add(new Alien(900, 100));
        controller.checkCollisionsWithMissile();
        missiles.add(new Missile(200, 100));
        aliens.add(new Alien(200, 100));
        controller.checkCollisionsWithMissile();
        int comboTicks = controller.getComboTicks();
        missiles.add(new Missile(500, -GameConstants.COMPONENT_SIZE - 1));

        controller.cleanupOffscreenObjects();
        controller.checkCollisionsWithMissile();

        assertEquals(2, controller.getComboMultiplier());
        assertEquals(comboTicks, controller.getComboTicks());
    }

    @Test
    void lifeLossAndWaveClearResetComboAfterScoring() {
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = newController(missiles, aliens);
        startPlaying(controller);
        aliens.clear();
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));
        aliens.add(new Alien(200, 100));
        controller.checkCollisionsWithMissile();
        missiles.add(new Missile(200, 100));
        controller.checkCollisionsWithMissile();

        assertEquals(30, controller.getScore());
        assertEquals(2, controller.getComboMultiplier());

        controller.tick();

        assertEquals(2, controller.getWave());
        assertEquals(30, controller.getScore());
        assertEquals(1, controller.getComboMultiplier());
        assertEquals(0, controller.getComboTicks());

        aliens.clear();
        missiles.add(new Missile(300, 100));
        aliens.add(new Alien(300, 100));
        aliens.add(new Alien(startX(), startY()));
        controller.checkCollisionsWithMissile();
        missiles.add(new Missile(400, 100));
        aliens.add(new Alien(400, 100));
        controller.checkCollisionsWithMissile();

        assertEquals(2, controller.getComboMultiplier());

        controller.checkCollisionsWithSpaceShip();

        assertEquals(1, controller.getComboMultiplier());
        assertEquals(0, controller.getComboTicks());
    }

    @Test
    void rapidFireDoesNotChangeComboProgressionRules() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        List<PowerUp> powerUps = new ArrayList<>();
        GameController controller = new GameController(
            spaceship,
            missiles,
            new ArrayList<>(),
            aliens,
            powerUps,
            null, new Random(), new SilentSoundPlayer()
        );
        startPlaying(controller);
        powerUps.add(new PowerUp(PowerUpType.RAPID_FIRE, startX(), startY()));
        controller.checkCollisionsWithPowerUp();
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));
        controller.checkCollisionsWithMissile();

        assertTrue(controller.isRapidFireActive());
        assertEquals(1, controller.getComboMultiplier());

        missiles.add(new Missile(200, 100));
        missiles.add(new Missile(300, 100));
        aliens.add(new Alien(200, 100));
        aliens.add(new Alien(300, 100));
        controller.checkCollisionsWithMissile();

        assertEquals(2, controller.getComboMultiplier());
    }

    @Test
    void comboTimerPausesOutsidePlayingAndRestartClearsCombo() {
        Spaceship spaceship = new Spaceship(startX(), startY());
        List<Missile> missiles = new ArrayList<>();
        List<Alien> aliens = new ArrayList<>();
        GameController controller = new GameController(spaceship, missiles, new ArrayList<>(), aliens, null, new Random(), new SilentSoundPlayer());
        startPlaying(controller);
        aliens.clear();
        missiles.add(new Missile(100, 100));
        aliens.add(new Alien(100, 100));
        aliens.add(new Alien(200, 100));
        controller.checkCollisionsWithMissile();
        missiles.add(new Missile(200, 100));
        controller.checkCollisionsWithMissile();
        aliens.add(new Alien(100, GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE));
        controller.tick();
        int comboTicksAtGameOver = controller.getComboTicks();

        controller.tick();

        assertEquals(GameState.GAME_OVER, controller.getGameState());
        assertEquals(2, controller.getComboMultiplier());
        assertEquals(comboTicksAtGameOver, controller.getComboTicks());

        controller.handleKeyPressed(KeyEvent.VK_ENTER);

        assertEquals(GameState.PLAYING, controller.getGameState());
        assertEquals(1, controller.getComboMultiplier());
        assertEquals(0, controller.getComboTicks());
    }

    private GameController newController(List<Missile> missiles, List<Alien> aliens) {
        return newController(missiles, aliens, new ArrayList<>());
    }

    private GameController newController(List<Missile> missiles, List<Alien> aliens, List<AlienExplosion> explosions) {
        return new GameController(
            new Spaceship(500, 680),
            missiles,
            new ArrayList<>(),
            aliens,
            explosions,
            new ArrayList<>(),
            null, new Random(), new SilentSoundPlayer()
        );
    }

    private GameController newController(List<Missile> missiles, List<Alien> aliens, Random random) {
        return new GameController(
            new Spaceship(500, 680),
            missiles,
            new ArrayList<>(),
            aliens,
            null,
            random,
            new SilentSoundPlayer()
        );
    }

    private GameController newController(List<Missile> missiles, List<Alien> aliens, ProfileStore profileStore) {
        return new GameController(
            new Spaceship(500, 680),
            missiles,
            new ArrayList<>(),
            aliens,
            new ArrayList<>(),
            new ArrayList<>(),
            null,
            new Random(1),
            new SilentSoundPlayer(),
            profileStore
        );
    }

    private void startPlaying(GameController controller) {
        if (!controller.getProfileMenuState().hasSelectedProfile()) {
            selectTestProfile(controller);
        }
        controller.handleKeyPressed(KeyEvent.VK_ENTER);
    }

    private void selectTestProfile(GameController controller) {
        controller.replaceProfilesForTesting(List.of(new PlayerProfile("Test Player", Integer.MAX_VALUE)));
    }

    private void typeProfileName(GameController controller, String name) {
        for (int index = 0; index < name.length(); index++) {
            controller.handleKeyPressed(KeyEvent.VK_UNDEFINED, name.charAt(index));
        }
    }

    private void enterTournamentSetup(GameController controller, int playerCount, String... names) {
        controller.handleKeyPressed(KeyEvent.VK_ESCAPE);
        controller.handleKeyPressed(KeyEvent.VK_RIGHT);
        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        controller.handleKeyPressed(KeyEvent.VK_UNDEFINED, (char) ('0' + playerCount));
        controller.handleKeyPressed(KeyEvent.VK_ENTER);
        for (String name : names) {
            for (int index = 0; index < name.length(); index++) {
                controller.handleKeyPressed(KeyEvent.VK_UNDEFINED, name.charAt(index));
            }
            controller.handleKeyPressed(KeyEvent.VK_ENTER);
        }
    }

    private int startX() {
        return (GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE) / 2;
    }

    private int startY() {
        return GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE - GameConstants.SPACESHIP_START_BOTTOM_MARGIN;
    }

    private void enterGameOverBySpaceshipCollisions(
        GameController controller,
        List<Alien> aliens,
        Spaceship spaceship
    ) {
        aliens.clear();
        for (int hit = 0; hit < 3; hit++) {
            aliens.add(new Alien(spaceship.getX(), spaceship.getY()));
            controller.checkCollisionsWithSpaceShip();
        }
    }

    private static Rectangle alienArea(Alien alien) {
        return new Rectangle(
            alien.getX(),
            alien.getY(),
            GameConstants.COMPONENT_SIZE,
            GameConstants.COMPONENT_SIZE
        );
    }

    private static class AlwaysFireRandom extends Random {
        @Override
        public double nextDouble() {
            return 0.0;
        }

        @Override
        public int nextInt(int bound) {
            return 0;
        }
    }

    private static class FixedIntRandom extends Random {
        private final int value;

        private FixedIntRandom(int value) {
            this.value = value;
        }

        @Override
        public double nextDouble() {
            return 1.0;
        }

        @Override
        public int nextInt(int bound) {
            return Math.floorMod(value, bound);
        }
    }

    private static class CountingSoundPlayer extends ArcadeSoundPlayer {
        private int startBackgroundMusicCalls;
        private int stopBackgroundMusicCalls;
        private int playLifeLossCalls;

        @Override public void playShoot() {}
        @Override public void playExplosion() {}

        @Override
        public synchronized void startBackgroundMusic() {
            startBackgroundMusicCalls++;
        }

        @Override
        public synchronized void stopBackgroundMusic() {
            stopBackgroundMusicCalls++;
        }

        @Override
        public void playLifeLoss() {
            playLifeLossCalls++;
        }
    }

    private static class CountingProfileStore extends ProfileStore {
        private final List<PlayerProfile> loadedProfiles;
        private final boolean failSave;
        private int saveCalls;
        private List<PlayerProfile> savedProfiles = List.of();

        private CountingProfileStore(List<PlayerProfile> loadedProfiles, boolean failSave) {
            super(Path.of("test-profiles.tsv"));
            this.loadedProfiles = loadedProfiles;
            this.failSave = failSave;
        }

        @Override
        public List<PlayerProfile> loadProfiles() {
            return loadedProfiles;
        }

        @Override
        public SaveResult saveProfiles(List<PlayerProfile> profiles) {
            saveCalls++;
            savedProfiles = List.copyOf(profiles);
            return failSave
                ? new SaveResult(false, "save failed")
                : new SaveResult(true, "");
        }
    }

    private static class CountingDropRandom extends Random {
        private final double value;
        private int doubleCalls;

        private CountingDropRandom(double value) {
            this.value = value;
        }

        @Override
        public double nextDouble() {
            doubleCalls++;
            return value;
        }
    }

    private static class ScriptedRandom extends Random {
        private final double[] doubles;
        private final int[] ints;
        private int doubleIndex;
        private int intIndex;

        private ScriptedRandom(double[] doubles, int[] ints) {
            this.doubles = doubles;
            this.ints = ints;
        }

        @Override
        public double nextDouble() {
            if (doubleIndex >= doubles.length) {
                return doubles[doubles.length - 1];
            }
            return doubles[doubleIndex++];
        }

        @Override
        public int nextInt(int bound) {
            if (intIndex >= ints.length) {
                return 0;
            }
            return ints[intIndex++];
        }
    }

    private static class SilentSoundPlayer extends ArcadeSoundPlayer {
        @Override public void playShoot() {}
        @Override public void playExplosion() {}
        @Override public void playLifeLoss() {}
        @Override public synchronized void startBackgroundMusic() {}
        @Override public synchronized void stopBackgroundMusic() {}
    }
}
