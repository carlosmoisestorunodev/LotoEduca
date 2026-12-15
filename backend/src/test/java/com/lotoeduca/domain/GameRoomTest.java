package com.lotoeduca.domain;

import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.service.BoardGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameRoomTest {

    private static final String ROOM_CODE = "A7K9M2";
    private static final String DECK_ID = "math-multiplication";

    @Test
    void shouldDefaultIntervalSecondsToFiveWhenNull() {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, null, host);

        assertEquals(5, room.getIntervalSeconds());
        assertEquals(RoomStatus.WAITING_FOR_PLAYERS, room.getStatus());
        assertEquals(1, room.getPlayers().size());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 10})
    void shouldAcceptAllowedIntervalsOnCreationAndUpdate(int validInterval) {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, validInterval, host);
        assertEquals(validInterval, room.getIntervalSeconds());

        room.updateConfig("sess-1", DECK_ID, validInterval);
        assertEquals(validInterval, room.getIntervalSeconds());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 4, 6, 7, 11, -3})
    void shouldRejectDisallowedIntervalOnCreation(int invalidInterval) {
        Player host = new Player("p-1", "sess-1", "Carlos", true);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> new GameRoom(ROOM_CODE, DECK_ID, invalidInterval, host)
        );

        assertEquals(RoomErrorCode.INVALID_INTERVAL, ex.getErrorCode());
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 4, 6, 11})
    void shouldRejectDisallowedIntervalOnConfigUpdate(int invalidInterval) {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 5, host);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> room.updateConfig("sess-1", "chemistry-elements", invalidInterval)
        );

        assertEquals(RoomErrorCode.INVALID_INTERVAL, ex.getErrorCode());
        // Atomic validation: deckId must remain unchanged when interval is invalid
        assertEquals(DECK_ID, room.getDeckId());
        assertEquals(5, room.getIntervalSeconds());
    }

    @Test
    void shouldThrowRoomFullWhenAddingFifthPlayer() {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 5, host);
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));
        room.addPlayer(new Player("p-3", "sess-3", "Luis", false));
        room.addPlayer(new Player("p-4", "sess-4", "Sofía", false));

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> room.addPlayer(new Player("p-5", "sess-5", "Mateo", false))
        );

        assertEquals(RoomErrorCode.ROOM_FULL, ex.getErrorCode());
        assertEquals(4, room.getPlayers().size());
    }

    @Test
    void shouldThrowNotHostWhenNonHostUpdatesConfig() {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 5, host);
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> room.updateConfig("sess-2", "english-verbs", 3)
        );

        assertEquals(RoomErrorCode.NOT_HOST, ex.getErrorCode());
        assertEquals(DECK_ID, room.getDeckId());
        assertEquals(5, room.getIntervalSeconds());
    }

    @Test
    void canStartShouldReturnFalseWithOnePlayerAndTrueWithTwoToFourPlayersForHost() {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 5, host);

        assertFalse(room.canStart("sess-1"));

        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));
        assertTrue(room.canStart("sess-1"));
        assertFalse(room.canStart("sess-2"));

        room.addPlayer(new Player("p-3", "sess-3", "Luis", false));
        assertTrue(room.canStart("sess-1"));

        room.addPlayer(new Player("p-4", "sess-4", "Sofía", false));
        assertTrue(room.canStart("sess-1"));
    }

    @Test
    void shouldRejectJoiningWhenRoomIsNotWaitingForPlayers() {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 5, host);
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));
        room.transitionTo(RoomStatus.PLAYING);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> room.addPlayer(new Player("p-3", "sess-3", "Luis", false))
        );

        assertEquals(RoomErrorCode.ROOM_NOT_ACCEPTING_PLAYERS, ex.getErrorCode());
    }

    @Test
    void resetToLobbyShouldClearGameStateFromFinishedAndBeIdempotentInWaiting() {
        Deck deck = sampleDeck();
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        Player guest = new Player("p-2", "sess-2", "Ana", false);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 5, host);
        room.addPlayer(guest);

        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(7L)), new Random(7L));
        room.startPlaying();
        room.drawNextCard();
        host.incrementMarkedCount();
        guest.incrementMarkedCount();
        room.finishGame();

        room.resetToLobby();

        assertEquals(RoomStatus.WAITING_FOR_PLAYERS, room.getStatus());
        assertTrue(room.getCalledCardIds().isEmpty());
        assertEquals(0, room.getNextCardIndex());
        assertTrue(room.getPlayerBoard("p-1").isEmpty());
        assertTrue(room.getPlayerBoard("p-2").isEmpty());
        assertEquals(0, host.getMarkedCount());
        assertEquals(0, guest.getMarkedCount());

        // Idempotent second call when already WAITING_FOR_PLAYERS
        room.resetToLobby();
        assertEquals(RoomStatus.WAITING_FOR_PLAYERS, room.getStatus());
    }

    @Test
    void resetToLobbyShouldRejectPlayingAndCountdownStates() {
        Deck deck = sampleDeck();
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        Player guest = new Player("p-2", "sess-2", "Ana", false);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 5, host);
        room.addPlayer(guest);

        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(7L)), new Random(7L));
        RoomDomainException countdownEx = assertThrows(RoomDomainException.class, room::resetToLobby);
        assertEquals(RoomErrorCode.ROOM_NOT_FINISHED, countdownEx.getErrorCode());

        room.startPlaying();
        RoomDomainException playingEx = assertThrows(RoomDomainException.class, room::resetToLobby);
        assertEquals(RoomErrorCode.ROOM_NOT_FINISHED, playingEx.getErrorCode());
    }

    private static Deck sampleDeck() {
        List<Card> cards = IntStream.rangeClosed(1, Deck.EXPECTED_CARD_COUNT)
                .mapToObj(i -> new Card(i, "Q" + i, "A" + i))
                .toList();
        return new Deck(DECK_ID, "Tablas", "MATHEMATICS", "es", cards);
    }
}
