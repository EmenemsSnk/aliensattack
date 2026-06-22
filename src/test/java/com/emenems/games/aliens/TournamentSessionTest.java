package com.emenems.games.aliens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emenems.games.aliens.TournamentMenuState.Phase;
import com.emenems.games.aliens.TournamentMenuState.Standing;
import java.awt.event.KeyEvent;
import java.util.List;
import org.junit.jupiter.api.Test;

class TournamentSessionTest {

    private static void type(TournamentSession session, String text) {
        for (int i = 0; i < text.length(); i++) {
            session.handleSetupKeyPressed(0, text.charAt(i));
        }
    }

    private static TournamentSession.SetupSignal confirm(TournamentSession session) {
        return session.handleSetupKeyPressed(KeyEvent.VK_ENTER, KeyEvent.CHAR_UNDEFINED);
    }

    @Test
    void beginStartsInCountPhaseWithMinimumPlayers() {
        TournamentSession session = new TournamentSession();
        session.begin();

        TournamentMenuState state = session.buildMenuState();
        assertEquals(Phase.PICK_COUNT, state.setupPhase());
        assertEquals(2, state.playerCount());
    }

    @Test
    void countSelectionClampsBetweenTwoAndFour() {
        TournamentSession session = new TournamentSession();
        session.begin();

        session.handleSetupKeyPressed(KeyEvent.VK_LEFT, KeyEvent.CHAR_UNDEFINED);
        assertEquals(2, session.buildMenuState().playerCount());

        for (int i = 0; i < 10; i++) {
            session.handleSetupKeyPressed(KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED);
        }
        assertEquals(4, session.buildMenuState().playerCount());
    }

    @Test
    void digitKeySetsPlayerCountWithinRange() {
        TournamentSession session = new TournamentSession();
        session.begin();

        session.handleSetupKeyPressed(0, '3');
        assertEquals(3, session.buildMenuState().playerCount());

        session.handleSetupKeyPressed(0, '9');
        assertEquals(3, session.buildMenuState().playerCount());
    }

    @Test
    void confirmCountMovesToNameEntry() {
        TournamentSession session = new TournamentSession();
        session.begin();
        session.handleSetupKeyPressed(0, '2');

        confirm(session);

        assertEquals(Phase.ENTER_NAMES, session.buildMenuState().setupPhase());
    }

    @Test
    void emptyNameIsRejected() {
        TournamentSession session = newTwoPlayerSetupAtNames();

        TournamentSession.SetupSignal signal = confirm(session);

        assertEquals(TournamentSession.SetupSignal.NONE, signal);
        assertEquals(1, session.currentPlayerNumber());
    }

    @Test
    void duplicateNameIsRejected() {
        TournamentSession session = newTwoPlayerSetupAtNames();
        type(session, "Alice");
        confirm(session);

        type(session, "alice");
        TournamentSession.SetupSignal signal = confirm(session);

        assertEquals(TournamentSession.SetupSignal.NONE, signal);
        assertEquals("Name already used", session.buildMenuState().message());
    }

    @Test
    void enteringAllNamesCompletesSetup() {
        TournamentSession session = newTwoPlayerSetupAtNames();

        type(session, "Alice");
        assertEquals(TournamentSession.SetupSignal.NONE, confirm(session));

        type(session, "Bob");
        assertEquals(TournamentSession.SetupSignal.COMPLETED, confirm(session));
        assertEquals(Phase.READY, session.buildMenuState().setupPhase());
        assertEquals("Alice", session.currentPlayerName());
    }

    @Test
    void escapeDuringSetupCancels() {
        TournamentSession session = newTwoPlayerSetupAtNames();

        TournamentSession.SetupSignal signal =
            session.handleSetupKeyPressed(KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED);

        assertEquals(TournamentSession.SetupSignal.CANCELLED, signal);
    }

    @Test
    void roundFlowAdvancesThroughPlayersAndCompletes() {
        TournamentSession session = newCompletedSetup("Alice", "Bob");

        assertEquals("Alice", session.currentPlayerName());
        session.recordScore(100);
        assertTrue(session.hasNextPlayer());
        assertFalse(session.isComplete());

        session.advance();
        assertEquals("Bob", session.currentPlayerName());
        session.recordScore(250);
        assertFalse(session.hasNextPlayer());
        assertTrue(session.isComplete());
    }

    @Test
    void resultsAreRankedByScoreDescending() {
        TournamentSession session = newCompletedSetup("Alice", "Bob", "Cara");
        session.recordScore(100);
        session.advance();
        session.recordScore(300);
        session.advance();
        session.recordScore(200);

        List<Standing> standings = session.results();
        assertEquals("Bob", standings.get(0).name());
        assertEquals(1, standings.get(0).rank());
        assertTrue(standings.get(0).winner());
        assertEquals("Cara", standings.get(1).name());
        assertEquals(2, standings.get(1).rank());
        assertEquals("Alice", standings.get(2).name());
        assertEquals(3, standings.get(2).rank());
        assertFalse(standings.get(2).winner());
    }

    @Test
    void tiedTopScoresAreCoWinners() {
        TournamentSession session = newCompletedSetup("Alice", "Bob", "Cara");
        session.recordScore(300);
        session.advance();
        session.recordScore(300);
        session.advance();
        session.recordScore(100);

        List<Standing> standings = session.results();
        assertEquals(1, standings.get(0).rank());
        assertTrue(standings.get(0).winner());
        assertEquals(1, standings.get(1).rank());
        assertTrue(standings.get(1).winner());
        assertEquals(3, standings.get(2).rank());
        assertFalse(standings.get(2).winner());
    }

    @Test
    void restartWithSamePlayersKeepsRosterAndClearsScores() {
        TournamentSession session = newCompletedSetup("Alice", "Bob");
        session.recordScore(100);
        session.advance();
        session.recordScore(250);
        assertTrue(session.isComplete());

        session.restartWithSamePlayers();

        assertFalse(session.isComplete());
        assertEquals("Alice", session.currentPlayerName());
        assertEquals(1, session.currentPlayerNumber());
        assertTrue(session.hasNextPlayer());
        assertTrue(session.results().isEmpty());
    }

    private static TournamentSession newTwoPlayerSetupAtNames() {
        TournamentSession session = new TournamentSession();
        session.begin();
        session.handleSetupKeyPressed(0, '2');
        confirm(session);
        return session;
    }

    private static TournamentSession newCompletedSetup(String... playerNames) {
        TournamentSession session = new TournamentSession();
        session.begin();
        session.handleSetupKeyPressed(0, (char) ('0' + playerNames.length));
        confirm(session);
        for (String name : playerNames) {
            type(session, name);
            confirm(session);
        }
        return session;
    }
}
