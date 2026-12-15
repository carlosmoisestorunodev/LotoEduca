package com.lotoeduca.application;

import com.lotoeduca.application.dto.BoardAssignedPayload;
import com.lotoeduca.application.dto.GameCountdownPayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.DealNextCardUseCase;
import com.lotoeduca.application.usecase.StartGameUseCase;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.port.DeckProvider;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StartGameUseCaseTest {

    private static final String ROOM_CODE = "C5R7T9";

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private DeckProvider deckProvider;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private RoomSchedulerPort roomSchedulerPort;

    @Mock
    private DealNextCardUseCase dealNextCardUseCase;

    private StartGameUseCase useCase;
    private Deck deck;

    @BeforeEach
    void setUp() {
        useCase = new StartGameUseCase(
                roomRepository,
                deckProvider,
                new BoardGenerator(new Random(7L)),
                eventPublisher,
                roomSchedulerPort,
                dealNextCardUseCase
        );
        deck = sampleDeck();
    }

    @Test
    void shouldStartCountdownAssignBoardsAndScheduleFixedRateDealerAfterCountdown() {
        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 5,
                new Player("p-1", "sess-1", "Carlos", true));
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));

        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));
        when(deckProvider.findById(deck.deckId())).thenReturn(Optional.of(deck));

        useCase.execute(ROOM_CODE, "sess-1");

        assertEquals(RoomStatus.COUNTDOWN, room.getStatus());

        // Each player gets a private BOARD_ASSIGNED with 16 cells
        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<BoardAssignedPayload>> boardCaptor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishToSession(eq("sess-1"), eq(StartGameUseCase.USER_BOARD_QUEUE), boardCaptor.capture());
        assertEquals(WsEventType.BOARD_ASSIGNED, boardCaptor.getValue().type());
        assertEquals(16, boardCaptor.getValue().payload().cells().size());
        verify(eventPublisher).publishToSession(eq("sess-2"), eq(StartGameUseCase.USER_BOARD_QUEUE), any());

        // Room receives GAME_COUNTDOWN
        @SuppressWarnings("unchecked")
        ArgumentCaptor<WsEvent<GameCountdownPayload>> countdownCaptor = ArgumentCaptor.forClass(WsEvent.class);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), countdownCaptor.capture());
        assertEquals(WsEventType.GAME_COUNTDOWN, countdownCaptor.getValue().type());
        assertEquals(3, countdownCaptor.getValue().payload().secondsRemaining());

        // One-shot scheduled for 3000ms; invoking it transitions to PLAYING and starts fixed-rate dealer
        ArgumentCaptor<Runnable> countdownTaskCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(roomSchedulerPort).scheduleOneShot(eq(ROOM_CODE), eq(3000L), countdownTaskCaptor.capture());

        countdownTaskCaptor.getValue().run();
        assertEquals(RoomStatus.PLAYING, room.getStatus());
        verify(roomSchedulerPort).scheduleAtFixedRate(eq(ROOM_CODE), eq(5L), any(Runnable.class));
    }

    @Test
    void shouldRejectStartWhenRequesterIsNotHost() {
        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 5,
                new Player("p-1", "sess-1", "Carlos", true));
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));

        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));
        when(deckProvider.findById(deck.deckId())).thenReturn(Optional.of(deck));

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute(ROOM_CODE, "sess-2")
        );
        assertEquals(RoomErrorCode.NOT_HOST, ex.getErrorCode());
    }

    @Test
    void shouldRejectStartWhenFewerThanTwoPlayers() {
        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 5,
                new Player("p-1", "sess-1", "Carlos", true));

        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));
        when(deckProvider.findById(deck.deckId())).thenReturn(Optional.of(deck));

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute(ROOM_CODE, "sess-1")
        );
        assertEquals(RoomErrorCode.NOT_ENOUGH_PLAYERS, ex.getErrorCode());
    }

    private static Deck sampleDeck() {
        List<Card> cards = IntStream.rangeClosed(1, Deck.EXPECTED_CARD_COUNT)
                .mapToObj(i -> new Card(i, "Q" + i, "A" + i))
                .toList();
        return new Deck("math-multiplication", "Tablas", "MATHEMATICS", "es", cards);
    }
}
