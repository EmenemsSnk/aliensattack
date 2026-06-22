package com.emenems.games.aliens;

import com.emenems.games.aliens.profiles.ProfileNameValidator;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class TournamentSession {
    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 4;

    public enum SetupSignal {
        NONE,
        COMPLETED,
        CANCELLED
    }

    private TournamentMenuState.Phase phase = TournamentMenuState.Phase.PICK_COUNT;
    private int playerCount = MIN_PLAYERS;
    private final List<String> names = new ArrayList<>();
    private final List<Integer> scores = new ArrayList<>();
    private int currentIndex;
    private String draftName = "";
    private String message = "";

    public void begin() {
        phase = TournamentMenuState.Phase.PICK_COUNT;
        playerCount = MIN_PLAYERS;
        names.clear();
        scores.clear();
        currentIndex = 0;
        draftName = "";
        message = "Left/Right choose players    ENTER confirms";
    }

    public void reset() {
        phase = TournamentMenuState.Phase.PICK_COUNT;
        playerCount = MIN_PLAYERS;
        names.clear();
        scores.clear();
        currentIndex = 0;
        draftName = "";
        message = "";
    }

    public SetupSignal handleSetupKeyPressed(int keyCode, char keyChar) {
        if (keyCode == KeyEvent.VK_ESCAPE) {
            return SetupSignal.CANCELLED;
        }
        if (phase == TournamentMenuState.Phase.PICK_COUNT) {
            return handleCountKeyPressed(keyCode, keyChar);
        }
        return handleNameKeyPressed(keyCode, keyChar);
    }

    private SetupSignal handleCountKeyPressed(int keyCode, char keyChar) {
        if (keyCode == KeyEvent.VK_LEFT) {
            playerCount = Math.max(MIN_PLAYERS, playerCount - 1);
        } else if (keyCode == KeyEvent.VK_RIGHT) {
            playerCount = Math.min(MAX_PLAYERS, playerCount + 1);
        } else if (keyChar >= '0' && keyChar <= '9') {
            int requested = keyChar - '0';
            if (requested >= MIN_PLAYERS && requested <= MAX_PLAYERS) {
                playerCount = requested;
            }
        } else if (keyCode == KeyEvent.VK_ENTER) {
            phase = TournamentMenuState.Phase.ENTER_NAMES;
            currentIndex = 0;
            draftName = "";
            message = "Type a name    ENTER confirms";
        }
        return SetupSignal.NONE;
    }

    private SetupSignal handleNameKeyPressed(int keyCode, char keyChar) {
        if (keyCode == KeyEvent.VK_ENTER) {
            return confirmName();
        }
        if (keyCode == KeyEvent.VK_BACK_SPACE) {
            if (!draftName.isEmpty()) {
                draftName = draftName.substring(0, draftName.length() - 1);
            }
            return SetupSignal.NONE;
        }
        if (keyChar != KeyEvent.CHAR_UNDEFINED && ProfileNameValidator.isAllowedCharacter(keyChar)) {
            if (draftName.length() < ProfileNameValidator.MAX_NAME_LENGTH) {
                draftName += keyChar;
                message = "Type a name    ENTER confirms";
            } else {
                message = ProfileNameValidator.TOO_LONG_MESSAGE;
            }
        }
        return SetupSignal.NONE;
    }

    private SetupSignal confirmName() {
        ProfileNameValidator.ValidationResult result = ProfileNameValidator.validate(draftName);
        if (!result.valid()) {
            message = result.message();
            return SetupSignal.NONE;
        }
        if (nameAlreadyUsed(result.normalizedName())) {
            message = "Name already used";
            return SetupSignal.NONE;
        }

        names.add(result.normalizedName());
        draftName = "";
        if (names.size() >= playerCount) {
            phase = TournamentMenuState.Phase.READY;
            currentIndex = 0;
            message = "";
            return SetupSignal.COMPLETED;
        }
        currentIndex = names.size();
        message = "Type a name    ENTER confirms";
        return SetupSignal.NONE;
    }

    private boolean nameAlreadyUsed(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        return names.stream().anyMatch(existing -> existing.toLowerCase(Locale.ROOT).equals(key));
    }

    public void restartWithSamePlayers() {
        scores.clear();
        currentIndex = 0;
        phase = TournamentMenuState.Phase.READY;
        draftName = "";
        message = "";
    }

    public String currentPlayerName() {
        if (currentIndex < 0 || currentIndex >= names.size()) {
            return "";
        }
        return names.get(currentIndex);
    }

    public int currentPlayerNumber() {
        return currentIndex + 1;
    }

    public void recordScore(int score) {
        scores.add(score);
    }

    public boolean hasNextPlayer() {
        return currentIndex < playerCount - 1;
    }

    public void advance() {
        currentIndex++;
    }

    public boolean isComplete() {
        return scores.size() >= playerCount;
    }

    public List<TournamentMenuState.Standing> results() {
        List<Standing> ordered = new ArrayList<>();
        for (int i = 0; i < names.size() && i < scores.size(); i++) {
            ordered.add(new Standing(names.get(i), scores.get(i)));
        }
        ordered.sort(
            Comparator.comparingInt((Standing s) -> s.score).reversed()
                .thenComparing(s -> s.name)
        );

        int bestScore = ordered.isEmpty() ? 0 : ordered.get(0).score;
        List<TournamentMenuState.Standing> standings = new ArrayList<>();
        int rank = 0;
        int previousScore = Integer.MIN_VALUE;
        for (int i = 0; i < ordered.size(); i++) {
            Standing s = ordered.get(i);
            if (s.score != previousScore) {
                rank = i + 1;
                previousScore = s.score;
            }
            standings.add(new TournamentMenuState.Standing(rank, s.name, s.score, s.score == bestScore));
        }
        return standings;
    }

    public TournamentMenuState buildMenuState() {
        return new TournamentMenuState(
            phase,
            playerCount,
            currentPlayerNumber(),
            draftName,
            message,
            currentPlayerName(),
            results()
        );
    }

    private record Standing(String name, int score) {
    }
}
