package com.lotoeduca.application;

import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.UpdateConfigRequest;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.UpdateRoomConfigUseCase;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.port.DeckProvider;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UpdateRoomConfigUseCaseTest {

    private static final String ROOM_CODE = "A7K9M2";

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private DeckProvider deckProvider;

    private UpdateRoomConfigUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new UpdateRoomConfigUseCase(roomRepository, eventPublisher, deckProvider);
    }

    @Test
    void shouldAllowHostToUpdateDeckAndInterval() {
        GameRoom room = new GameRoom(ROOM_CODE, "math-multiplication", 5,
                new Player("p-1", "sess-host", "Carlos", true));
        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));
        when(deckProvider.existsById("chemistry-elements")).thenReturn(true);

        WsEvent<RoomStatePayload> event = useCase.execute(
                ROOM_CODE,
                "sess-host",
                new UpdateConfigRequest("chemistry-elements", 10)
        );

        assertEquals(WsEventType.ROOM_STATE_UPDATED, event.type());
        assertEquals("chemistry-elements", event.payload().deckId());
        assertEquals(10, event.payload().intervalSeconds());

        verify(roomRepository).save(room);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), eq(event));
    }

    @Test
    void shouldThrowNotHostWhenNonHostAttemptsToUpdateConfig() {
        GameRoom room = new GameRoom(ROOM_CODE, "math-multiplication", 5,
                new Player("p-1", "sess-host", "Carlos", true));
        room.addPlayer(new Player("p-2", "sess-guest", "Ana", false));
        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute(ROOM_CODE, "sess-guest", new UpdateConfigRequest("english-verbs", 3))
        );

        assertEquals(RoomErrorCode.NOT_HOST, ex.getErrorCode());
        verify(roomRepository, never()).save(any());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }

    @Test
    void shouldRejectIntervalOutOfRange() {
        GameRoom room = new GameRoom(ROOM_CODE, "math-multiplication", 5,
                new Player("p-1", "sess-host", "Carlos", true));
        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));
        when(deckProvider.existsById("english-verbs")).thenReturn(true);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute(ROOM_CODE, "sess-host", new UpdateConfigRequest("english-verbs", 2))
        );

        assertEquals(RoomErrorCode.INVALID_INTERVAL, ex.getErrorCode());
        verify(roomRepository, never()).save(any());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }

    @Test
    void shouldThrowDeckNotFoundWhenHostSelectsUnknownDeck() {
        GameRoom room = new GameRoom(ROOM_CODE, "math-multiplication", 5,
                new Player("p-1", "sess-host", "Carlos", true));
        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));
        when(deckProvider.existsById("non-existent-deck")).thenReturn(false);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute(ROOM_CODE, "sess-host", new UpdateConfigRequest("non-existent-deck", 5))
        );

        assertEquals(RoomErrorCode.DECK_NOT_FOUND, ex.getErrorCode());
        verify(roomRepository, never()).save(any());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }

    @Test
    void shouldThrowRoomNotFoundWhenUpdatingMissingRoom() {
        when(roomRepository.findByCode("XXXXXX")).thenReturn(Optional.empty());

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute("XXXXXX", "sess-host", new UpdateConfigRequest("english-verbs", 3))
        );

        assertEquals(RoomErrorCode.ROOM_NOT_FOUND, ex.getErrorCode());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }
}
