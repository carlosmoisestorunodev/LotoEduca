package com.lotoeduca.application;

import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.RequestRematchUseCase;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.service.BoardGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestRematchUseCaseTest {

    private static final String ROOM_CODE = "A7K9M2";

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private EventPublisher eventPublisher;

    private RequestRematchUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new RequestRematchUseCase(roomRepository, eventPublisher);
    }

    @Test
    void shouldResetFinishedRoomToLobbyAllowDeckChangeAndStartSecondMatch() {
        Deck mathDeck = sampleDeck("math-multiplication");
        Deck chemDeck = sampleDeck("chemistry-elements");

        Player host = new Player("p-1", "sess-host", "Carlos", true);
        Player guest = new Player("p-2", "sess-guest", "Ana", false);
        GameRoom room = new GameRoom(ROOM_CODE, mathDeck.deckId(), 5, host);
        room.addPlayer(guest);

        // First match finishes
        room.startCountdown("sess-host", mathDeck, new BoardGenerator(new Random(1L)), new Random(1L));
        room.startPlaying();
        room.drawNextCard();
        host.incrementMarkedCount();
        room.finishGame();

        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));

        WsEvent<RoomStatePayload> event = useCase.execute(ROOM_CODE, "sess-host");

        assertEquals(WsEventType.ROOM_STATE_UPDATED, event.type());
        assertEquals(RoomStatus.WAITING_FOR_PLAYERS, event.payload().status());
        assertEquals(0, event.payload().players().getFirst().markedCount());
        verify(roomRepository).save(room);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), eq(event));

        // Host can now change deck & interval to 10s and start a second match
        room.updateConfig("sess-host", chemDeck.deckId(), 10);
        assertEquals("chemistry-elements", room.getDeckId());
        assertEquals(10, room.getIntervalSeconds());

        room.startCountdown("sess-host", chemDeck, new BoardGenerator(new Random(2L)), new Random(2L));
        assertEquals(RoomStatus.COUNTDOWN, room.getStatus());
    }

    @Test
    void shouldThrowRoomNotFoundWhenRoomDoesNotExist() {
        when(roomRepository.findByCode("ZZZZZZ")).thenReturn(Optional.empty());

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute("ZZZZZZ", "sess-host")
        );

        assertEquals(RoomErrorCode.ROOM_NOT_FOUND, ex.getErrorCode());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }

    @Test
    void shouldRejectRematchFromSessionNotInRoom() {
        GameRoom room = new GameRoom(ROOM_CODE, "math-multiplication", 5,
                new Player("p-1", "sess-host", "Carlos", true));
        room.finishGame();
        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute(ROOM_CODE, "sess-intruder")
        );

        assertEquals(RoomErrorCode.PLAYER_NOT_IN_ROOM, ex.getErrorCode());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }

    private static Deck sampleDeck(String deckId) {
        List<Card> cards = IntStream.rangeClosed(1, Deck.EXPECTED_CARD_COUNT)
                .mapToObj(i -> new Card(i, "Q" + i, "A" + i))
                .toList();
        return new Deck(deckId, "Title " + deckId, "CUSTOM", "es", cards);
    }
}
