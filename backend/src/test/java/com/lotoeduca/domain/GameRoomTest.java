package com.lotoeduca.domain;

import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.model.RoomStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameRoomTest {

    private static final String ROOM_CODE = "A7K9M2";
    private static final String DECK_ID = "math-multiplication";

    @Test
    void shouldDefaultIntervalSecondsToFourWhenNull() {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, null, host);

        assertEquals(4, room.getIntervalSeconds());
        assertEquals(RoomStatus.WAITING_FOR_PLAYERS, room.getStatus());
        assertEquals(1, room.getPlayers().size());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 6, 10, -3})
    void shouldRejectOutOfRangeIntervalOnCreation(int invalidInterval) {
        Player host = new Player("p-1", "sess-1", "Carlos", true);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> new GameRoom(ROOM_CODE, DECK_ID, invalidInterval, host)
        );

        assertEquals(RoomErrorCode.INVALID_INTERVAL, ex.getErrorCode());
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 6})
    void shouldRejectOutOfRangeIntervalOnConfigUpdate(int invalidInterval) {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 4, host);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> room.updateConfig("sess-1", "chemistry-elements", invalidInterval)
        );

        assertEquals(RoomErrorCode.INVALID_INTERVAL, ex.getErrorCode());
        // Atomic validation: deckId must remain unchanged when interval is invalid
        assertEquals(DECK_ID, room.getDeckId());
        assertEquals(4, room.getIntervalSeconds());
    }

    @Test
    void shouldThrowRoomFullWhenAddingFifthPlayer() {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 4, host);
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
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 4, host);
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> room.updateConfig("sess-2", "english-verbs", 3)
        );

        assertEquals(RoomErrorCode.NOT_HOST, ex.getErrorCode());
        assertEquals(DECK_ID, room.getDeckId());
        assertEquals(4, room.getIntervalSeconds());
    }

    @Test
    void canStartShouldReturnFalseWithOnePlayerAndTrueWithTwoToFourPlayersForHost() {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 4, host);

        // 1 player -> false
        assertFalse(room.canStart("sess-1"));

        // 2 players -> true for host, false for guest
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));
        assertTrue(room.canStart("sess-1"));
        assertFalse(room.canStart("sess-2"));

        // 3 players -> true for host
        room.addPlayer(new Player("p-3", "sess-3", "Luis", false));
        assertTrue(room.canStart("sess-1"));

        // 4 players -> true for host
        room.addPlayer(new Player("p-4", "sess-4", "Sofía", false));
        assertTrue(room.canStart("sess-1"));
    }

    @Test
    void shouldRejectJoiningWhenRoomIsNotWaitingForPlayers() {
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        GameRoom room = new GameRoom(ROOM_CODE, DECK_ID, 4, host);
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));
        room.transitionTo(RoomStatus.PLAYING);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> room.addPlayer(new Player("p-3", "sess-3", "Luis", false))
        );

        assertEquals(RoomErrorCode.ROOM_NOT_ACCEPTING_PLAYERS, ex.getErrorCode());
    }
}
