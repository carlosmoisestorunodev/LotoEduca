package com.lotoeduca.application;

import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.JoinRoomRequest;
import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.JoinRoomUseCase;
import com.lotoeduca.application.usecase.LeaveRoomUseCase;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.PlayerMatchRecord;
import com.lotoeduca.domain.model.PlayerOutcome;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;
import com.lotoeduca.domain.service.BoardGenerator;
import com.lotoeduca.infrastructure.persistence.InMemoryRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class LeaveRoomUseCaseTest {

    private static final String ROOM_CODE = "F6H8J2";

    private RoomRepository roomRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private RoomSchedulerPort roomSchedulerPort;

    private LeaveRoomUseCase leaveUseCase;
    private JoinRoomUseCase joinUseCase;

    @BeforeEach
    void setUp() {
        roomRepository = new InMemoryRoomRepository();
        leaveUseCase = new LeaveRoomUseCase(roomRepository, eventPublisher, roomSchedulerPort);
        joinUseCase = new JoinRoomUseCase(roomRepository, eventPublisher);
    }

    @Test
    void leavingTwoPlayerMatchGrantsOpponentAbandonedVictoryAndRecordsAbandonedOutcome() {
        Deck deck = sampleDeck();
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        Player guest = new Player("p-2", "sess-2", "Ana", false);
        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 5, host);
        room.addPlayer(guest);
        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(1L)), new Random(1L));
        room.startPlaying();
        host.incrementMarkedCount();
        guest.incrementMarkedCount();
        guest.incrementMarkedCount();
        roomRepository.save(room);

        leaveUseCase.execute(ROOM_CODE, "sess-2");

        assertEquals(RoomStatus.FINISHED, room.getStatus());
        assertEquals(1, room.getPlayers().size());
        assertTrue(roomRepository.findBySessionId("sess-2").isEmpty(), "Left session must be unbound");
        verify(roomSchedulerPort).cancel(ROOM_CODE);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<GameOverPayload>> captor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), captor.capture());

        WsEvent<GameOverPayload> event = captor.getValue();
        assertEquals(WsEventType.GAME_OVER, event.type());
        GameOverPayload payload = event.payload();
        assertEquals(GameOverPayload.REASON_OPPONENT_ABANDONED, payload.reason());
        assertEquals("p-1", payload.winnerId());
        assertEquals("Carlos", payload.winnerName());
        assertTrue(payload.winningLine().isEmpty());

        assertEquals(2, payload.standings().size());
        PlayerMatchRecord winnerRecord = payload.standings().stream()
                .filter(r -> r.playerId().equals("p-1"))
                .findFirst().orElseThrow();
        PlayerMatchRecord abandonedRecord = payload.standings().stream()
                .filter(r -> r.playerId().equals("p-2"))
                .findFirst().orElseThrow();

        assertEquals(PlayerOutcome.WINNER, winnerRecord.outcome());
        assertEquals(1, winnerRecord.markedCount());
        assertEquals(PlayerOutcome.ABANDONED, abandonedRecord.outcome());
        assertEquals(2, abandonedRecord.markedCount());
    }

    @Test
    void leavingThreePlayerMatchKeepsGamePlayingAndMigratesHost() {
        Deck deck = sampleDeck();
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        Player guest1 = new Player("p-2", "sess-2", "Ana", false);
        Player guest2 = new Player("p-3", "sess-3", "Luis", false);
        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 5, host);
        room.addPlayer(guest1);
        room.addPlayer(guest2);
        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(2L)), new Random(2L));
        room.startPlaying();
        roomRepository.save(room);

        // Host abandons -> match continues for Ana & Luis, Ana becomes host
        leaveUseCase.execute(ROOM_CODE, "sess-1");

        assertEquals(RoomStatus.PLAYING, room.getStatus());
        assertEquals(2, room.getPlayers().size());
        assertEquals("Ana", room.getPlayers().getFirst().getName());
        assertTrue(room.getPlayers().getFirst().isHost());
        assertTrue(roomRepository.findBySessionId("sess-1").isEmpty());
        verify(roomSchedulerPort, never()).cancel(ROOM_CODE);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<RoomStatePayload>> captor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), captor.capture());
        assertEquals(WsEventType.ROOM_STATE_UPDATED, captor.getValue().type());
        assertEquals(2, captor.getValue().payload().players().size());

        // Standings include the abandoned host with ABANDONED outcome
        List<PlayerMatchRecord> standings = room.buildStandings("p-2");
        assertEquals(3, standings.size());
        assertTrue(standings.stream().anyMatch(r -> r.playerId().equals("p-1") && r.outcome() == PlayerOutcome.ABANDONED));
    }

    @Test
    void rejoinDuringPlayingFailsWithGameInProgressAndSucceedsAfterResetToLobby() {
        Deck deck = sampleDeck();
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        Player guest1 = new Player("p-2", "sess-2", "Ana", false);
        Player guest2 = new Player("p-3", "sess-3", "Luis", false);
        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 5, host);
        room.addPlayer(guest1);
        room.addPlayer(guest2);
        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(3L)), new Random(3L));
        room.startPlaying();
        roomRepository.save(room);

        // Luis leaves mid-match (2 players remain -> room stays PLAYING)
        leaveUseCase.execute(ROOM_CODE, "sess-3");
        assertEquals(RoomStatus.PLAYING, room.getStatus());

        // Luis tries to rejoin while match is still PLAYING -> GAME_IN_PROGRESS
        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> joinUseCase.execute(ROOM_CODE, "sess-3", new JoinRoomRequest("Luis"))
        );
        assertEquals(RoomErrorCode.GAME_IN_PROGRESS, ex.getErrorCode());
        assertEquals("La partida está en curso. Espera a que termine para unirte nuevamente.", ex.getMessage());

        // Match ends and resets to lobby -> Luis can rejoin with the same session!
        room.finishGame();
        room.resetToLobby();
        roomRepository.save(room);

        WsEvent<RoomStatePayload> rejoinEvent = joinUseCase.execute(ROOM_CODE, "sess-3", new JoinRoomRequest("Luis"));
        assertEquals(3, rejoinEvent.payload().players().size());
        assertTrue(roomRepository.findBySessionId("sess-3").isPresent());
    }

    private static Deck sampleDeck() {
        List<Card> cards = IntStream.rangeClosed(1, Deck.EXPECTED_CARD_COUNT)
                .mapToObj(i -> new Card(i, "Q" + i, "A" + i))
                .toList();
        return new Deck("math-multiplication", "Tablas", "MATHEMATICS", "es", cards);
    }
}
