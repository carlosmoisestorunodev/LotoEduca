package com.lotoeduca.application;

import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.HandleDisconnectUseCase;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;
import com.lotoeduca.domain.service.BoardGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HandleDisconnectUseCaseTest {

    private static final String ROOM_CODE = "D4F7G9";

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private RoomSchedulerPort roomSchedulerPort;

    private HandleDisconnectUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new HandleDisconnectUseCase(roomRepository, eventPublisher, roomSchedulerPort);
    }

    @Test
    void shouldBeIdempotentWhenSessionDoesNotBelongToAnyRoom() {
        when(roomRepository.findBySessionId("unknown-sess")).thenReturn(Optional.empty());

        useCase.execute("unknown-sess");

        verify(roomSchedulerPort, never()).cancel(any());
        verify(eventPublisher, never()).publishToRoom(any(), any());
        verify(roomRepository, never()).deleteByCode(any());
    }

    @Test
    void shouldRevertCountdownToWaitingAndCancelSchedulerAndPromoteHostWhenPlayersDropBelowTwo() {
        Deck deck = sampleDeck();
        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 4,
                new Player("p-1", "sess-1", "Carlos", true));
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));
        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(5L)), new Random(5L));

        when(roomRepository.findBySessionId("sess-1")).thenReturn(Optional.of(room));

        // Host disconnects during COUNTDOWN -> 1 player left -> revert to WAITING_FOR_PLAYERS
        useCase.execute("sess-1");

        assertEquals(RoomStatus.WAITING_FOR_PLAYERS, room.getStatus());
        assertEquals(1, room.getPlayers().size());
        assertEquals("Ana", room.getPlayers().getFirst().getName());
        assertTrue(room.getPlayers().getFirst().isHost(), "Remaining player must be promoted to host");

        verify(roomSchedulerPort).cancel(ROOM_CODE);
        verify(roomRepository).save(room);
        verify(roomRepository, never()).deleteByCode(any());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<RoomStatePayload>> captor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), captor.capture());

        assertEquals(WsEventType.ROOM_STATE_UPDATED, captor.getValue().type());
        assertEquals(RoomStatus.WAITING_FOR_PLAYERS, captor.getValue().payload().status());
        assertEquals(1, captor.getValue().payload().players().size());
        assertTrue(captor.getValue().payload().players().getFirst().isHost());
    }

    @Test
    void shouldFinishWithInsufficientPlayersAndCancelSchedulerWhenPlayingDropsToOnePlayer() {
        Deck deck = sampleDeck();
        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 4,
                new Player("p-1", "sess-1", "Carlos", true));
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));
        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(5L)), new Random(5L));
        room.startPlaying();

        when(roomRepository.findBySessionId("sess-2")).thenReturn(Optional.of(room));

        useCase.execute("sess-2");

        assertEquals(RoomStatus.FINISHED, room.getStatus());
        assertEquals(1, room.getPlayers().size());
        verify(roomSchedulerPort).cancel(ROOM_CODE);
        verify(roomRepository).save(room);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<GameOverPayload>> captor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), captor.capture());

        assertEquals(WsEventType.GAME_OVER, captor.getValue().type());
        GameOverPayload payload = captor.getValue().payload();
        assertEquals(GameOverPayload.REASON_INSUFFICIENT_PLAYERS, payload.reason());
        assertNull(payload.winnerId());
        assertNull(payload.winnerName());
        assertTrue(payload.winningLine().isEmpty());
    }

    @Test
    void shouldContinuePlayingAndMigrateHostWhenThreePlayersAndHostDisconnects() {
        Deck deck = sampleDeck();
        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 4,
                new Player("p-1", "sess-1", "Carlos", true));
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));
        room.addPlayer(new Player("p-3", "sess-3", "Luis", false));
        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(5L)), new Random(5L));
        room.startPlaying();

        when(roomRepository.findBySessionId("sess-1")).thenReturn(Optional.of(room));

        useCase.execute("sess-1");

        assertEquals(RoomStatus.PLAYING, room.getStatus());
        assertEquals(2, room.getPlayers().size());
        assertTrue(room.getPlayers().getFirst().isHost());
        assertEquals("Ana", room.getPlayers().getFirst().getName());

        verify(roomSchedulerPort, never()).cancel(any());
        verify(roomRepository).save(room);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<RoomStatePayload>> captor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), captor.capture());
        assertEquals(WsEventType.ROOM_STATE_UPDATED, captor.getValue().type());
    }

    @Test
    void shouldCloseAndDeleteRoomWhenLastPlayerDisconnectsInFinishedState() {
        GameRoom room = new GameRoom(ROOM_CODE, "math-multiplication", 4,
                new Player("p-1", "sess-1", "Carlos", true));
        room.finishGame();

        when(roomRepository.findBySessionId("sess-1")).thenReturn(Optional.of(room));

        useCase.execute("sess-1");

        assertEquals(RoomStatus.CLOSED, room.getStatus());
        verify(roomRepository).deleteByCode(ROOM_CODE);
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }

    private static Deck sampleDeck() {
        List<Card> cards = IntStream.rangeClosed(1, Deck.EXPECTED_CARD_COUNT)
                .mapToObj(i -> new Card(i, "Q" + i, "A" + i))
                .toList();
        return new Deck("math-multiplication", "Tablas", "MATHEMATICS", "es", cards);
    }
}
