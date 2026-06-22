package com.emenems.games.aliens;

import java.util.List;
import java.util.Objects;

public record TournamentMenuState(
    Phase setupPhase,
    int playerCount,
    int currentPlayerNumber,
    String draftName,
    String message,
    String currentPlayerName,
    List<Standing> standings
) {
    public enum Phase {
        PICK_COUNT,
        ENTER_NAMES,
        READY
    }

    public TournamentMenuState {
        standings = List.copyOf(Objects.requireNonNull(standings, "standings"));
    }

    public static TournamentMenuState empty() {
        return new TournamentMenuState(Phase.PICK_COUNT, 2, 1, "", "", "", List.of());
    }

    public String nameEntryPrompt() {
        return "Player " + currentPlayerNumber + " of " + playerCount;
    }

    public record Standing(int rank, String name, int score, boolean winner) {
    }
}
