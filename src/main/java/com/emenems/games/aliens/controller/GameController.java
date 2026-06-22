package com.emenems.games.aliens.controller;

import com.emenems.games.aliens.GameConstants;
import com.emenems.games.aliens.GameMode;
import com.emenems.games.aliens.GameRules;
import com.emenems.games.aliens.GameSession;
import com.emenems.games.aliens.GameState;
import com.emenems.games.aliens.TournamentMenuState;
import com.emenems.games.aliens.TournamentSession;
import com.emenems.games.aliens.audio.ArcadeSoundPlayer;
import com.emenems.games.aliens.gamemachines.Alien;
import com.emenems.games.aliens.gamemachines.AlienExplosion;
import com.emenems.games.aliens.gamemachines.AlienType;
import com.emenems.games.aliens.gamemachines.AlienMissile;
import com.emenems.games.aliens.gamemachines.Missile;
import com.emenems.games.aliens.gamemachines.PowerUp;
import com.emenems.games.aliens.gamemachines.PowerUpType;
import com.emenems.games.aliens.gamemachines.Spaceship;
import com.emenems.games.aliens.gui.GamePanel;
import com.emenems.games.aliens.gui.GamePanelState;
import com.emenems.games.aliens.profiles.PlayerProfile;
import com.emenems.games.aliens.profiles.ProfileManager;
import com.emenems.games.aliens.profiles.ProfileMenuState;
import com.emenems.games.aliens.profiles.ProfileStore;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.swing.Timer;

public class GameController implements ActionListener {
    private static final int TIMER_DELAY_MS = 16;
    private static final int ALIEN_COUNT = 6;
    private static final int ALIEN_START_MIN_Y = 30;
    private static final int ALIEN_START_X_JITTER = 20;
    private static final int ALIEN_START_Y_JITTER = 90;
    private static final int BOSS_SPAWN_MARGIN_X = 96;
    static final int MAX_ALIEN_MISSILES = 5;
    private static final int PLAYER_FIRE_COOLDOWN_TICKS = 14;
    private static final int RAPID_FIRE_COOLDOWN_TICKS = 7;
    private static final int ALIEN_MISSILE_HITBOX_X_OFFSET = 9;
    private static final int ALIEN_MISSILE_HITBOX_WIDTH = 7;

    private final Spaceship spaceship;
    private final List<Missile> missiles;
    private final List<AlienMissile> alienMissiles;
    private final List<Alien> aliens;
    private final List<AlienExplosion> alienExplosions;
    private final List<PowerUp> powerUps;
    private final GamePanel gamePanel;
    private final Random random;
    private final ArcadeSoundPlayer soundPlayer;
    private final ProfileManager profileManager;
    private final GameSession session = new GameSession();
    private final TournamentSession tournament = new TournamentSession();
    private final Set<Integer> pressedMovementKeys = new HashSet<>();
    private GameMode currentMode = GameMode.SINGLE_PLAYER;
    private int modeSelectIndex;
    private int gameOverIndex;
    private int tournamentResultsIndex;
    private Timer timer;
    private int playerFireCooldownTicks;
    private boolean spacePressed;

    public GameController(
        Spaceship spaceship,
        List<Missile> missiles,
        List<AlienMissile> alienMissiles,
        List<Alien> aliens,
        GamePanel gamePanel
    ) {
        this(spaceship, missiles, alienMissiles, aliens, new ArrayList<>(), new ArrayList<>(), gamePanel);
    }

    public GameController(
        Spaceship spaceship,
        List<Missile> missiles,
        List<AlienMissile> alienMissiles,
        List<Alien> aliens,
        List<PowerUp> powerUps,
        GamePanel gamePanel
    ) {
        this(
            spaceship,
            missiles,
            alienMissiles,
            aliens,
            new ArrayList<>(),
            powerUps,
            gamePanel,
            new Random(),
            new ArcadeSoundPlayer(),
            new ProfileStore()
        );
    }

    public GameController(
        Spaceship spaceship,
        List<Missile> missiles,
        List<AlienMissile> alienMissiles,
        List<Alien> aliens,
        List<AlienExplosion> alienExplosions,
        List<PowerUp> powerUps,
        GamePanel gamePanel
    ) {
        this(
            spaceship,
            missiles,
            alienMissiles,
            aliens,
            alienExplosions,
            powerUps,
            gamePanel,
            new Random(),
            new ArcadeSoundPlayer(),
            new ProfileStore()
        );
    }

    GameController(
        Spaceship spaceship,
        List<Missile> missiles,
        List<AlienMissile> alienMissiles,
        List<Alien> aliens,
        GamePanel gamePanel,
        Random random,
        ArcadeSoundPlayer soundPlayer
    ) {
        this(
            spaceship,
            missiles,
            alienMissiles,
            aliens,
            new ArrayList<>(),
            new ArrayList<>(),
            gamePanel,
            random,
            soundPlayer,
            new ProfileStore()
        );
    }

    GameController(
        Spaceship spaceship,
        List<Missile> missiles,
        List<AlienMissile> alienMissiles,
        List<Alien> aliens,
        List<PowerUp> powerUps,
        GamePanel gamePanel,
        Random random,
        ArcadeSoundPlayer soundPlayer
    ) {
        this(
            spaceship,
            missiles,
            alienMissiles,
            aliens,
            new ArrayList<>(),
            powerUps,
            gamePanel,
            random,
            soundPlayer,
            new ProfileStore()
        );
    }

    GameController(
        Spaceship spaceship,
        List<Missile> missiles,
        List<AlienMissile> alienMissiles,
        List<Alien> aliens,
        List<AlienExplosion> alienExplosions,
        List<PowerUp> powerUps,
        GamePanel gamePanel,
        Random random,
        ArcadeSoundPlayer soundPlayer
    ) {
        this(
            spaceship,
            missiles,
            alienMissiles,
            aliens,
            alienExplosions,
            powerUps,
            gamePanel,
            random,
            soundPlayer,
            new ProfileStore()
        );
    }

    GameController(
        Spaceship spaceship,
        List<Missile> missiles,
        List<AlienMissile> alienMissiles,
        List<Alien> aliens,
        List<AlienExplosion> alienExplosions,
        List<PowerUp> powerUps,
        GamePanel gamePanel,
        Random random,
        ArcadeSoundPlayer soundPlayer,
        ProfileStore profileStore
    ) {
        this.spaceship = spaceship;
        this.missiles = missiles;
        this.alienMissiles = alienMissiles;
        this.aliens = aliens;
        this.alienExplosions = alienExplosions;
        this.powerUps = powerUps;
        this.gamePanel = gamePanel;
        this.random = random;
        this.soundPlayer = soundPlayer;
        this.profileManager = new ProfileManager(profileStore);
    }

    public void initialize() {
        profileManager.loadProfiles();
        session.enterModeSelect();
        generateSpaceObjects();
        updatePanelState();
        gamePanel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKeyPressed(e.getKeyCode(), e.getKeyChar());
            }

            @Override
            public void keyReleased(KeyEvent e) {
                handleKeyReleased(e.getKeyCode());
            }
        });
        timer = new Timer(TIMER_DELAY_MS, this);
        timer.start();
    }

    private void generateSpaceObjects() {
        aliens.clear();
        if (GameRules.isBossWave(session.getWave())) {
            spawnBossWave();
            return;
        }

        double alienSpeed = GameRules.alienSpeedForWave(session.getWave());
        int laneSpacing = (GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE) / ALIEN_COUNT;
        int specialIndex = GameRules.hasSpecialAlien(session.getWave()) ? random.nextInt(ALIEN_COUNT) : -1;
        for (int index = 0; index < ALIEN_COUNT; index++) {
            int laneX = index * laneSpacing + (laneSpacing - GameConstants.COMPONENT_SIZE) / 2;
            int x = laneX + random.nextInt(ALIEN_START_X_JITTER * 2 + 1) - ALIEN_START_X_JITTER;
            int y = ALIEN_START_MIN_Y + random.nextInt(ALIEN_START_Y_JITTER + 1);
            aliens.add(index == specialIndex
                ? Alien.special(x, y, alienSpeed)
                : new Alien(x, y, alienSpeed));
        }
    }

    private void spawnBossWave() {
        int minBossX = BOSS_SPAWN_MARGIN_X;
        int maxBossX = GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE - BOSS_SPAWN_MARGIN_X;
        int spawnX = minBossX + random.nextInt(maxBossX - minBossX + 1);
        aliens.add(Alien.boss(spawnX, GameRules.bossTopLaneY()));
    }

    void handleKeyPressed(int keyCode) {
        handleKeyPressed(keyCode, KeyEvent.CHAR_UNDEFINED);
    }

    void handleKeyPressed(int keyCode, char keyChar) {
        switch (session.getGameState()) {
            case MODE_SELECT -> handleModeSelectKeyPressed(keyCode, keyChar);
            case START_MENU -> handleStartMenuKeyPressed(keyCode, keyChar);
            case TOURNAMENT_SETUP -> handleTournamentSetupKeyPressed(keyCode, keyChar);
            case TOURNAMENT_INTERMISSION -> {
                if (keyCode == KeyEvent.VK_ENTER) {
                    startTournamentRound();
                }
            }
            case TOURNAMENT_RESULTS -> handleTournamentResultsKeyPressed(keyCode);
            case GAME_OVER -> handleGameOverKeyPressed(keyCode);
            case PAUSED -> {
                if (keyCode == KeyEvent.VK_P) {
                    resumeGame();
                }
            }
            case PLAYING -> handlePlayingKeyPressed(keyCode);
        }
    }

    private void handleModeSelectKeyPressed(int keyCode, char keyChar) {
        if (keyCode == KeyEvent.VK_LEFT || keyChar == '1') {
            modeSelectIndex = 0;
        } else if (keyCode == KeyEvent.VK_RIGHT || keyChar == '2') {
            modeSelectIndex = 1;
        } else if (keyCode == KeyEvent.VK_ENTER) {
            confirmModeSelection();
            return;
        }
        updatePanelState();
        repaintGamePanel();
    }

    private void confirmModeSelection() {
        if (modeSelectIndex == 1) {
            currentMode = GameMode.TOURNAMENT;
            tournament.begin();
            session.enterTournamentSetup();
        } else {
            currentMode = GameMode.SINGLE_PLAYER;
            session.enterStartMenu();
        }
        updatePanelState();
        repaintGamePanel();
    }

    private void handleTournamentSetupKeyPressed(int keyCode, char keyChar) {
        TournamentSession.SetupSignal signal = tournament.handleSetupKeyPressed(keyCode, keyChar);
        switch (signal) {
            case COMPLETED -> session.enterTournamentIntermission();
            case CANCELLED -> returnToModeSelect();
            case NONE -> { }
        }
        updatePanelState();
        repaintGamePanel();
    }

    private void returnToModeSelect() {
        tournament.reset();
        currentMode = GameMode.SINGLE_PLAYER;
        modeSelectIndex = 0;
        session.enterModeSelect();
        updatePanelState();
        repaintGamePanel();
    }

    private void startTournamentRound() {
        startNewRun();
        soundPlayer.startBackgroundMusic();
        repaintGamePanel();
    }

    private void handleTournamentResultsKeyPressed(int keyCode) {
        if (keyCode == KeyEvent.VK_LEFT) {
            tournamentResultsIndex = 0;
            updatePanelState();
            repaintGamePanel();
        } else if (keyCode == KeyEvent.VK_RIGHT) {
            tournamentResultsIndex = 1;
            updatePanelState();
            repaintGamePanel();
        } else if (keyCode == KeyEvent.VK_ENTER) {
            if (tournamentResultsIndex == 0) {
                tournament.restartWithSamePlayers();
                session.enterTournamentIntermission();
                updatePanelState();
                repaintGamePanel();
            } else {
                returnToModeSelect();
            }
        }
    }

    private void handleGameOverKeyPressed(int keyCode) {
        if (keyCode == KeyEvent.VK_LEFT) {
            gameOverIndex = 0;
            updatePanelState();
            repaintGamePanel();
        } else if (keyCode == KeyEvent.VK_RIGHT) {
            gameOverIndex = 1;
            updatePanelState();
            repaintGamePanel();
        } else if (keyCode == KeyEvent.VK_ENTER) {
            if (gameOverIndex == 1) {
                returnToModeSelect();
            } else {
                restartGame();
            }
        }
    }

    private void handleStartMenuKeyPressed(int keyCode, char keyChar) {
        profileManager.clearNewBestScore();
        if (profileManager.isInputMode()) {
            profileManager.handleProfileInputKeyPressed(keyCode, keyChar);
            updatePanelState();
            repaintGamePanel();
            return;
        }

        if (keyCode == KeyEvent.VK_ESCAPE) {
            returnToModeSelect();
        } else if (keyCode == KeyEvent.VK_ENTER) {
            startGame();
        } else if (keyCode == KeyEvent.VK_N) {
            profileManager.beginProfileInput();
            updatePanelState();
            repaintGamePanel();
        } else if (keyCode == KeyEvent.VK_LEFT) {
            profileManager.selectPreviousProfile();
            updatePanelState();
            repaintGamePanel();
        } else if (keyCode == KeyEvent.VK_RIGHT) {
            profileManager.selectNextProfile();
            updatePanelState();
            repaintGamePanel();
        }
    }

    private void handlePlayingKeyPressed(int keyCode) {
        if (keyCode == KeyEvent.VK_P) {
            pauseGame();
        } else if (keyCode == KeyEvent.VK_SPACE) {
            spacePressed = true;
            firePlayerMissileIfReady();
        } else if (isMovementKey(keyCode)) {
            pressedMovementKeys.add(keyCode);
        }
    }

    void handleKeyReleased(int keyCode) {
        if (keyCode == KeyEvent.VK_SPACE) {
            spacePressed = false;
        }
        if (isMovementKey(keyCode)) {
            pressedMovementKeys.remove(keyCode);
        }
    }

    private boolean isMovementKey(int keyCode) {
        return keyCode == KeyEvent.VK_LEFT
            || keyCode == KeyEvent.VK_RIGHT
            || keyCode == KeyEvent.VK_UP
            || keyCode == KeyEvent.VK_DOWN;
    }

    private void moveSpaceshipFromPressedKeys() {
        int moveStep = session.isSpeedBoostActive()
            ? GameRules.speedBoostMoveStep()
            : Spaceship.defaultMoveStep();
        if (pressedMovementKeys.contains(KeyEvent.VK_LEFT)) {
            spaceship.moveLeft(moveStep);
        }
        if (pressedMovementKeys.contains(KeyEvent.VK_RIGHT)) {
            spaceship.moveRight(moveStep);
        }
        if (pressedMovementKeys.contains(KeyEvent.VK_UP)) {
            spaceship.moveUp(moveStep);
        }
        if (pressedMovementKeys.contains(KeyEvent.VK_DOWN)) {
            spaceship.moveDown(moveStep);
        }
        spaceship.clampToBounds(
            0,
            0,
            GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE,
            GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE
        );
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        tick();
        repaintGamePanel();
    }

    void tick() {
        if (session.getGameState() != GameState.PLAYING) {
            updatePanelState();
            return;
        }

        updateHitFeedback();
        session.tickWaveMessage();
        session.tickRapidFire();
        session.tickSpeedBoost();
        session.tickCombo();
        updatePlayerFireCooldown();
        fireHeldPlayerMissileIfReady();
        moveSpaceshipFromPressedKeys();
        updateAlienExplosions();
        moveAliens();
        missiles.forEach(Missile::move);
        alienMissiles.forEach(AlienMissile::move);
        powerUps.forEach(PowerUp::move);
        fireAlienMissileIfReady();
        checkCollisions();
        if (session.getGameState() != GameState.PLAYING) {
            updatePanelState();
            return;
        }
        checkAlienInvasion();
        if (session.getGameState() != GameState.PLAYING) {
            updatePanelState();
            return;
        }
        cleanupOffscreenObjects();
        advanceWaveIfCleared();
        updatePanelState();
    }

    private void checkCollisions() {
        checkCollisionsWithMissile();
        checkCollisionsWithAlienMissile();
        checkCollisionsWithSpaceShip();
        checkCollisionsWithPowerUp();
    }

    void checkCollisionsWithSpaceShip() {
        Rectangle spaceshipArea = new Rectangle(spaceship.getX(), spaceship.getY(), GameConstants.COMPONENT_SIZE, GameConstants.COMPONENT_SIZE);
        Alien collidingAlien = null;

        for (Alien alien : aliens) {
            Rectangle alienArea = new Rectangle(alien.getX(), alien.getY(), GameConstants.COMPONENT_SIZE,
                GameConstants.COMPONENT_SIZE);
            if (spaceshipArea.intersects(alienArea)) {
                collidingAlien = alien;
                break;
            }
        }

        if (collidingAlien == null) {
            return;
        }

        if (collidingAlien.isBoss()) {
            return;
        }

        aliens.remove(collidingAlien);
        if (!session.consumeShield()) {
            loseLife();
        }
    }

    void checkCollisionsWithMissile() {
        Set<Missile> missilesToRemove = new HashSet<>();
        Set<Alien> aliensToRemove = new HashSet<>();
        int bossKills = 0;

        for (Missile missile : missiles) {
            Rectangle missileArea = objectArea(missile.getX(), missile.getY());
            for (Alien alien : aliens) {
                if (aliensToRemove.contains(alien)) {
                    continue;
                }

                Rectangle alienArea = objectArea(alien.getX(), alien.getY());
                if (alienArea.intersects(missileArea)) {
                    missilesToRemove.add(missile);
                    if (alien.takeHit()) {
                        aliensToRemove.add(alien);
                        if (alien.isBoss()) {
                            bossKills++;
                        }
                    }
                    break;
                }
            }
        }

        missiles.removeAll(missilesToRemove);
        spawnAlienExplosions(aliensToRemove);
        spawnBossRewards(aliensToRemove);
        spawnSupportPowerUps(aliensToRemove);
        aliens.removeAll(aliensToRemove);
        session.addAlienKills(aliensToRemove.size() - bossKills);
        if (bossKills > 0) {
            session.addAlienKills(bossKills);
            session.addBossBonus();
        }
        if (!aliensToRemove.isEmpty()) {
            soundPlayer.playExplosion();
        }
    }

    void checkCollisionsWithAlienMissile() {
        AlienMissile collidingMissile = null;
        Rectangle spaceshipArea = objectArea(spaceship.getX(), spaceship.getY());

        for (AlienMissile alienMissile : alienMissiles) {
            if (spaceshipArea.intersects(alienMissileArea(alienMissile))) {
                collidingMissile = alienMissile;
                break;
            }
        }

        if (collidingMissile == null) {
            return;
        }

        alienMissiles.remove(collidingMissile);
        if (!session.consumeShield()) {
            loseLife();
        }
    }

    void checkCollisionsWithPowerUp() {
        Rectangle spaceshipArea = objectArea(spaceship.getX(), spaceship.getY());
        PowerUp collectedPowerUp = powerUps.stream()
            .filter(powerUp -> spaceshipArea.intersects(objectArea(powerUp.getX(), powerUp.getY())))
            .findFirst()
            .orElse(null);

        if (collectedPowerUp == null) {
            return;
        }

        powerUps.remove(collectedPowerUp);
        applyPowerUpEffect(collectedPowerUp.getType());
    }

    void cleanupOffscreenObjects() {
        missiles.removeIf(missile -> missile.getY() + GameConstants.COMPONENT_SIZE < 0);
        alienMissiles.removeIf(missile -> missile.getY() > GameConstants.PANEL_HEIGHT);
        powerUps.removeIf(powerUp -> powerUp.getY() > GameConstants.PANEL_HEIGHT);
        aliens.removeIf(alien ->
            alien.getY() > GameConstants.PANEL_HEIGHT
                || alien.getX() + GameConstants.COMPONENT_SIZE < 0
                || alien.getX() > GameConstants.PANEL_WIDTH);
    }

    int getScore() {
        return session.getScore();
    }

    int getWave() {
        return session.getWave();
    }

    int getLives() {
        return session.getLives();
    }

    GameState getGameState() {
        return session.getGameState();
    }

    boolean isHitFeedbackActive() {
        return session.isHitFeedbackActive();
    }

    ProfileMenuState getProfileMenuState() {
        return profileManager.buildMenuState();
    }

    GameMode getCurrentMode() {
        return currentMode;
    }

    TournamentMenuState getTournamentMenuState() {
        return tournament.buildMenuState();
    }

    int getModeSelectIndex() {
        return modeSelectIndex;
    }

    int getGameOverIndex() {
        return gameOverIndex;
    }

    int getTournamentResultsIndex() {
        return tournamentResultsIndex;
    }

    void replaceProfilesForTesting(List<PlayerProfile> testProfiles) {
        profileManager.replaceProfilesForTesting(testProfiles);
    }

    String getGameOverTitle() {
        return session.getGameOverTitle();
    }

    boolean isRapidFireActive() {
        return session.isRapidFireActive();
    }

    boolean isWaveMessageActive() {
        return session.isWaveMessageActive();
    }

    int getWaveMessageTicks() {
        return session.getWaveMessageTicks();
    }

    int getRapidFireTicks() {
        return session.getRapidFireTicks();
    }

    boolean isShieldActive() {
        return session.isShieldActive();
    }

    boolean isSpeedBoostActive() {
        return session.isSpeedBoostActive();
    }

    int getSpeedBoostTicks() {
        return session.getSpeedBoostTicks();
    }

    int getComboMultiplier() {
        return session.getComboMultiplier();
    }

    int getComboTicks() {
        return session.getComboTicks();
    }

    int getPlayerFireCooldownTicks() {
        return playerFireCooldownTicks;
    }

    void loadProfiles() {
        profileManager.loadProfiles();
    }

    private Rectangle objectArea(int x, int y) {
        return new Rectangle(x, y, GameConstants.COMPONENT_SIZE, GameConstants.COMPONENT_SIZE);
    }

    private Rectangle alienMissileArea(AlienMissile alienMissile) {
        return new Rectangle(
            alienMissile.getX() + ALIEN_MISSILE_HITBOX_X_OFFSET,
            alienMissile.getY(),
            ALIEN_MISSILE_HITBOX_WIDTH,
            GameConstants.COMPONENT_SIZE
        );
    }

    private void advanceWaveIfCleared() {
        if (!aliens.isEmpty()) {
            return;
        }

        session.advanceWave();
        generateSpaceObjects();
    }

    private void updatePanelState() {
        if (gamePanel != null) {
            gamePanel.updateGameState(new GamePanelState(
                session.getScore(),
                session.getWave(),
                session.getLives(),
                session.getGameState(),
                session.isHitFeedbackActive(),
                session.getGameOverTitle(),
                session.isWaveMessageActive(),
                session.getWaveMessageTicks(),
                session.isRapidFireActive(),
                session.getRapidFireTicks(),
                session.isShieldActive(),
                session.isSpeedBoostActive(),
                session.getSpeedBoostTicks(),
                session.getComboMultiplier(),
                session.getComboTicks(),
                profileManager.buildMenuState(),
                currentMode,
                modeSelectIndex,
                gameOverIndex,
                tournamentResultsIndex,
                tournament.buildMenuState()
            ));
        }
    }

    private void repaintGamePanel() {
        if (gamePanel != null) {
            gamePanel.repaint();
        }
    }

    private void startGame() {
        if (!profileManager.hasSelectedProfile()) {
            profileManager.setStatusMessage("Create or select a profile first");
            updatePanelState();
            repaintGamePanel();
            return;
        }
        resetSession();
        soundPlayer.startBackgroundMusic();
        repaintGamePanel();
    }

    private void restartGame() {
        resetSession();
        soundPlayer.startBackgroundMusic();
        repaintGamePanel();
    }

    private void pauseGame() {
        session.pause();
        clearHeldInput();
        soundPlayer.stopBackgroundMusic();
        updatePanelState();
        repaintGamePanel();
    }

    private void resumeGame() {
        session.resume();
        soundPlayer.startBackgroundMusic();
        updatePanelState();
        repaintGamePanel();
    }

    private void resetSession() {
        profileManager.onNewGameStarted();
        startNewRun();
    }

    private void startNewRun() {
        session.startOrRestart();
        spaceship.moveTo(
            (GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE) / 2,
            GameConstants.PANEL_HEIGHT - GameConstants.COMPONENT_SIZE - GameConstants.SPACESHIP_START_BOTTOM_MARGIN
        );
        missiles.clear();
        alienMissiles.clear();
        alienExplosions.clear();
        powerUps.clear();
        clearHeldInput();
        generateSpaceObjects();
        updatePanelState();
    }

    private void checkAlienInvasion() {
        boolean alienReachedBottom = aliens.stream()
            .filter(alien -> !alien.isBoss())
            .anyMatch(alien -> alien.getY() + GameConstants.COMPONENT_SIZE >= GameConstants.PANEL_HEIGHT);
        if (alienReachedBottom) {
            session.enterAlienInvasionGameOver();
            handleRunEnded();
        }
    }

    private void handleRunEnded() {
        clearInputAndStopMusic();
        if (currentMode == GameMode.TOURNAMENT) {
            tournament.recordScore(session.getScore());
            if (tournament.hasNextPlayer()) {
                tournament.advance();
                session.enterTournamentIntermission();
            } else {
                tournamentResultsIndex = 0;
                session.enterTournamentResults();
            }
        } else {
            gameOverIndex = 0;
            profileManager.onGameOverScoreUpdate(session.getScore());
        }
    }

    private void clearInputAndStopMusic() {
        clearHeldInput();
        soundPlayer.stopBackgroundMusic();
    }

    private void clearHeldInput() {
        pressedMovementKeys.clear();
        spacePressed = false;
        playerFireCooldownTicks = 0;
    }

    private void updateHitFeedback() {
        session.tickHitFeedback();
    }

    private void updatePlayerFireCooldown() {
        if (playerFireCooldownTicks > 0) {
            playerFireCooldownTicks--;
        }
    }

    private void fireHeldPlayerMissileIfReady() {
        if (spacePressed) {
            firePlayerMissileIfReady();
        }
    }

    private void firePlayerMissileIfReady() {
        if (playerFireCooldownTicks > 0) {
            return;
        }

        missiles.add(new Missile(spaceship.getX(), spaceship.getY() - GameConstants.COMPONENT_SIZE));
        playerFireCooldownTicks = session.isRapidFireActive()
            ? RAPID_FIRE_COOLDOWN_TICKS
            : PLAYER_FIRE_COOLDOWN_TICKS;
        soundPlayer.playShoot();
        repaintGamePanel();
    }

    void fireAlienMissileIfReady() {
        if (aliens.isEmpty() || alienMissiles.size() >= MAX_ALIEN_MISSILES) {
            return;
        }
        Alien alien = selectAlienShooter();
        double fireChance = alien.isBoss()
            ? GameRules.bossFireChance()
            : GameRules.alienFireChanceForWave(session.getWave(), aliens.size());
        if (random.nextDouble() > fireChance) {
            return;
        }

        if (alien.isBoss()) {
            fireBossBurst(alien);
            return;
        }

        int missileX = alien.getX();
        int missileY = alien.getY() + GameConstants.COMPONENT_SIZE;
        alienMissiles.add(new AlienMissile(missileX, missileY));
    }

    private void fireBossBurst(Alien boss) {
        int availableSlots = MAX_ALIEN_MISSILES - alienMissiles.size();
        int burstCount = Math.min(GameRules.bossBurstCount(), availableSlots);
        int centerIndex = burstCount / 2;
        for (int index = 0; index < burstCount; index++) {
            int offsetIndex = index - centerIndex;
            int missileX = boss.getX() + offsetIndex * GameRules.bossBurstSpacing();
            missileX = Math.clamp(missileX, 0, GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE);
            int missileY = boss.getY() + GameConstants.COMPONENT_SIZE;
            alienMissiles.add(new AlienMissile(missileX, missileY));
        }
    }

    private void spawnSupportPowerUps(Set<Alien> destroyedAliens) {
        for (Alien alien : destroyedAliens) {
            if (alien.isBoss()) {
                continue;
            }
            if (random.nextDouble() < GameRules.supportDropChance()) {
                int typeRoll = random.nextInt(GameRules.totalSupportDropWeight());
                PowerUpType type = GameRules.supportDropTypeForRoll(typeRoll);
                powerUps.add(new PowerUp(type, alien.getX(), alien.getY()));
            }
        }
    }

    private void spawnBossRewards(Set<Alien> destroyedAliens) {
        for (Alien alien : destroyedAliens) {
            if (!alien.isBoss()) {
                continue;
            }

            int rewardRoll = random.nextInt(GameRules.totalBossRewardWeight());
            PowerUpType rewardType = GameRules.bossRewardTypeForRoll(rewardRoll);
            powerUps.add(new PowerUp(rewardType, alien.getX(), alien.getY()));
        }
    }

    private void spawnAlienExplosions(Set<Alien> destroyedAliens) {
        destroyedAliens.forEach(alien -> alienExplosions.add(new AlienExplosion(alien.getX(), alien.getY())));
    }

    private void updateAlienExplosions() {
        alienExplosions.forEach(AlienExplosion::tick);
        alienExplosions.removeIf(AlienExplosion::isExpired);
    }

    private void loseLife() {
        session.loseLife();
        soundPlayer.playLifeLoss();
        if (session.getGameState() == GameState.GAME_OVER) {
            handleRunEnded();
        }
    }

    private void moveAliens() {
        int minX = 0;
        int maxX = GameConstants.PANEL_WIDTH - GameConstants.COMPONENT_SIZE;
        aliens.forEach(alien -> {
            alien.move(random, minX, maxX);
            Alien collidingAlien = findCollidingAlien(alien);
            if (alien.isSpecial() && collidingAlien != null) {
                alien.separateFrom(collidingAlien, minX, maxX);
            }
        });
    }

    private Alien selectAlienShooter() {
        int totalWeight = aliens.stream()
            .mapToInt(alien -> GameRules.alienFiringWeight(alien.getType() == AlienType.SPECIAL))
            .sum();
        int roll = random.nextInt(totalWeight);
        for (Alien alien : aliens) {
            roll -= GameRules.alienFiringWeight(alien.getType() == AlienType.SPECIAL);
            if (roll < 0) {
                return alien;
            }
        }
        return aliens.getFirst();
    }

    private Alien findCollidingAlien(Alien alien) {
        Rectangle alienArea = objectArea(alien.getX(), alien.getY());
        return aliens.stream()
            .filter(otherAlien -> otherAlien != alien)
            .filter(otherAlien -> alienArea.intersects(objectArea(otherAlien.getX(), otherAlien.getY())))
            .findFirst()
            .orElse(null);
    }

    private void applyPowerUpEffect(PowerUpType type) {
        switch (type) {
            case RAPID_FIRE -> session.activateRapidFire();
            case EXTRA_LIFE -> session.addExtraLife();
            case SHIELD -> session.activateShield();
            case SPEED_BOOST -> session.activateSpeedBoost();
        }
    }
}
