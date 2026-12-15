package com.lotoeduca.application;

import com.lotoeduca.application.dto.CardCalledPayload;
import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.DealNextCardUseCase;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DealNextCardUseCaseTest {

    private static final String ROOM_CODE = "B8P4Q3";

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private RoomSchedulerPort roomSchedulerPort;

    private DealNextCardUseCase useCase;
    private GameRoom room;

    @BeforeEach
    void setUp() {
        useCase = new DealNextCardUseCase(roomRepository, eventPublisher, roomSchedulerPort);

        Deck deck = sampleDeck();
        Player host = new Player("p-1", "sess-1", "Carlos", true);
        Player guest = new Player("p-2", "sess-2", "Ana", false);
        room = new GameRoom(ROOM_CODE, deck.deckId(), 4, host);
        room.addPlayer(guest);
        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(11L)), new Random(11L));
        room.startPlaying();
    }

    @Test
    void shouldDealAll54CardsAndThenFinishWithDeckExhaustedAndCancelScheduler() {
        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));

        for (int i = 1; i <= 54; i++) {
            useCase.execute(ROOM_CODE);
        }

        assertEquals(RoomStatus.PLAYING, room.getStatus());
        assertEquals(54, room.getCalledCardIds().size());
        verify(roomSchedulerPort, never()).cancel(ROOM_CODE);

        // 55th tick -> deck exhausted
        useCase.execute(ROOM_CODE);

        assertEquals(RoomStatus.FINISHED, room.getStatus());
        verify(roomSchedulerPort, times(1)).cancel(ROOM_CODE);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<?>> captor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher, times(55)).publishToRoom(eq(ROOM_CODE), captor.capture());

        WsEvent<?> firstEvent = captor.getAllValues().getFirst();
        assertEquals(WsEventType.CARD_CALLED, firstEvent.type());
        CardCalledPayload firstCard = (CardCalledPayload) firstEvent.payload();
        assertEquals(1, firstCard.cardNumber());
        assertEquals(54, firstCard.totalCards());
        assertEquals(4000L, firstCard.timeLimitMs());

        WsEvent<?> lastEvent = captor.getAllValues().getLast();
        assertEquals(WsEventType.GAME_OVER, lastEvent.type());
        GameOverPayload gameOver = (GameOverPayload) lastEvent.payload();
        assertEquals(GameOverPayload.REASON_DECK_EXHAUSTED, gameOver.reason());
        assertNull(gameOver.winnerId());
        assertNull(gameOver.winningLine());

        // Stale tick after FINISHED must be ignored without extra broadcasts
        useCase.execute(ROOM_CODE);
        verify(eventPublisher, times(55)).publishToRoom(eq(ROOM_CODE), any());
    }

    @Test
    void shouldAlwaysCancelSchedulerInFinallyEvenIfEventPublishFailsOnDeckExhausted() {
        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));

        for (int i = 0; i < 54; i++) {
            room.drawNextCard();
        }
        doThrow(new RuntimeException("Broker error"))
                .when(eventPublisher).publishToRoom(eq(ROOM_CODE), any());

        assertThrows(RuntimeException.class, () -> useCase.execute(ROOM_CODE));

        assertEquals(RoomStatus.FINISHED, room.getStatus());
        verify(roomSchedulerPort, times(1)).cancel(ROOM_CODE);
    }

    private static Deck sampleDeck() {
        List<Card> cards = IntStream.rangeClosed(1, Deck.EXPECTED_CARD_COUNT)
                .mapToObj(i -> new Card(i, "Q" + i, "A" + i))
                .toList();
        return new Deck("math-multiplication", "Tablas", "MATHEMATICS", "es", cards);
    }
}
