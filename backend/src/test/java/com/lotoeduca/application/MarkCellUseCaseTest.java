package com.lotoeduca.application;

import com.lotoeduca.application.dto.CellMarkedPayload;
import com.lotoeduca.application.dto.ErrorPayload;
import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.MarkCellRequest;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.MarkCellUseCase;
import com.lotoeduca.domain.model.Board4x4;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.MarkCellResult;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;
import com.lotoeduca.domain.service.BoardGenerator;
import com.lotoeduca.domain.service.WinConditionValidator;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MarkCellUseCaseTest {

    private static final String ROOM_CODE = "A7K9M2";

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private RoomSchedulerPort roomSchedulerPort;

    private MarkCellUseCase useCase;
    private GameRoom room;
    private Board4x4 hostBoard;

    @BeforeEach
    void setUp() {
        useCase = new MarkCellUseCase(
                roomRepository,
                eventPublisher,
                roomSchedulerPort,
                new WinConditionValidator()
        );

        Deck deck = sampleDeck();
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        Player guest = new Player("p-2", "sess-2", "Ana", false);
        room = new GameRoom(ROOM_CODE, deck.deckId(), 4, host);
        room.addPlayer(guest);
        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(42L)), new Random(42L));
        room.startPlaying();

        hostBoard = room.getPlayerBoard("p-1").orElseThrow();
        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));
    }

    @Test
    void shouldRejectWithCardNotCalledAndPublishPrivateErrorWithCellIndex() {
        Optional<MarkCellResult> result = useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(5));

        assertTrue(result.isEmpty());
        assertEquals(0, room.getPlayers().getFirst().getMarkedCount());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<ErrorPayload>> captor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishErrorToSession(eq("sess-1"), captor.capture());

        WsEvent<ErrorPayload> event = captor.getValue();
        assertEquals(WsEventType.ERROR, event.type());
        assertEquals("CARD_NOT_CALLED", event.payload().code());
        assertEquals(5, event.payload().cellIndex());
        verify(roomSchedulerPort, never()).cancel(ROOM_CODE);
    }

    @Test
    void shouldRejectWithCellAlreadyMarked() {
        int cardIdAtCell0 = hostBoard.getCell(0).getCardId();
        drawUntilCardCalled(cardIdAtCell0);

        // First valid mark
        Optional<MarkCellResult> first = useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(0));
        assertTrue(first.isPresent());

        // Second mark on same cell -> rejected
        Optional<MarkCellResult> second = useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(0));
        assertTrue(second.isEmpty());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<ErrorPayload>> captor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishErrorToSession(eq("sess-1"), captor.capture());

        assertEquals("CELL_ALREADY_MARKED", captor.getValue().payload().code());
        assertEquals(0, captor.getValue().payload().cellIndex());
    }

    @Test
    void shouldAcceptValidMoveIncrementMarkedCountAndPublishCellMarked() {
        int cardIdAtCell3 = hostBoard.getCell(3).getCardId();
        drawUntilCardCalled(cardIdAtCell3);

        Optional<MarkCellResult> result = useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(3));

        assertTrue(result.isPresent());
        assertEquals(1, result.get().markedCount());
        assertEquals(1, room.getPlayers().getFirst().getMarkedCount());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<CellMarkedPayload>> captor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), captor.capture());

        WsEvent<CellMarkedPayload> event = captor.getValue();
        assertEquals(WsEventType.CELL_MARKED, event.type());
        assertEquals("p-1", event.payload().playerId());
        assertEquals(3, event.payload().cellIndex());
        assertEquals(1, event.payload().markedCount());
        verify(roomSchedulerPort, never()).cancel(ROOM_CODE);
    }

    @Test
    void shouldFinishGameCancelSchedulerAndPublishGameOverOnFourInARow() {
        // Ensure all 4 cards of row 0 (indices 0, 1, 2, 3) have been called
        for (int idx = 0; idx < 4; idx++) {
            drawUntilCardCalled(hostBoard.getCell(idx).getCardId());
        }

        // Mark cells 0, 1, 2
        assertTrue(useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(0)).isPresent());
        assertTrue(useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(1)).isPresent());
        assertTrue(useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(2)).isPresent());
        assertEquals(RoomStatus.PLAYING, room.getStatus());

        // Mark 4th cell (index 3) -> completes row 0
        Optional<MarkCellResult> winningMove = useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(3));
        assertTrue(winningMove.isPresent());
        assertTrue(winningMove.get().isWinner());
        assertEquals(List.of(0, 1, 2, 3), winningMove.get().winningLine());
        assertEquals(RoomStatus.FINISHED, room.getStatus());

        verify(roomSchedulerPort, times(1)).cancel(ROOM_CODE);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<?>> captor = ArgumentCaptor.forClass(WsEvent.class);
        // 4 CELL_MARKED + 1 GAME_OVER = 5 room broadcasts
        verify(eventPublisher, times(5)).publishToRoom(eq(ROOM_CODE), captor.capture());

        WsEvent<?> lastEvent = captor.getAllValues().getLast();
        assertEquals(WsEventType.GAME_OVER, lastEvent.type());
        GameOverPayload payload = (GameOverPayload) lastEvent.payload();
        assertEquals(GameOverPayload.REASON_WINNER_FOUND, payload.reason());
        assertEquals("p-1", payload.winnerId());
        assertEquals("Carlos", payload.winnerName());
        assertEquals(List.of(0, 1, 2, 3), payload.winningLine());
    }

    private void drawUntilCardCalled(int targetCardId) {
        while (!room.getCalledCardIds().contains(targetCardId)) {
            room.drawNextCard();
        }
    }

    private static Deck sampleDeck() {
        List<Card> cards = IntStream.rangeClosed(1, Deck.EXPECTED_CARD_COUNT)
                .mapToObj(i -> new Card(i, "Q" + i, "A" + i))
                .toList();
        return new Deck("math-multiplication", "Tablas", "MATHEMATICS", "es", cards);
    }
}
