package com.lotoeduca.application;

import com.lotoeduca.application.dto.JoinRoomRequest;
import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.JoinRoomUseCase;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JoinRoomUseCaseTest {

    private static final String ROOM_CODE = "A7K9M2";

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private EventPublisher eventPublisher;

    private JoinRoomUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new JoinRoomUseCase(roomRepository, eventPublisher);
    }

    @Test
    void shouldJoinExistingWaitingRoomAndBroadcastUpdatedState() {
        GameRoom room = new GameRoom(ROOM_CODE, "math-multiplication", 4,
                new Player("p-1", "sess-1", "Carlos", true));
        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));

        WsEvent<RoomStatePayload> event = useCase.execute("a7k9m2", "sess-2", new JoinRoomRequest("Ana"));

        assertEquals(WsEventType.ROOM_STATE_UPDATED, event.type());
        assertEquals(2, event.payload().players().size());
        assertEquals("Ana", event.payload().players().get(1).name());
        assertFalse(event.payload().players().get(1).isHost());

        verify(roomRepository).save(room);
        verify(eventPublisher).publishToRoom(eq(ROOM_CODE), eq(event));
    }

    @Test
    void shouldThrowRoomNotFoundWhenRoomDoesNotExist() {
        when(roomRepository.findByCode("ZZZZZZ")).thenReturn(Optional.empty());

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute("ZZZZZZ", "sess-2", new JoinRoomRequest("Ana"))
        );

        assertEquals(RoomErrorCode.ROOM_NOT_FOUND, ex.getErrorCode());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }

    @Test
    void shouldThrowRoomFullWhenFifthPlayerTriesToJoin() {
        GameRoom room = new GameRoom(ROOM_CODE, "math-multiplication", 4,
                new Player("p-1", "sess-1", "Carlos", true));
        room.addPlayer(new Player("p-2", "sess-2", "Ana", false));
        room.addPlayer(new Player("p-3", "sess-3", "Luis", false));
        room.addPlayer(new Player("p-4", "sess-4", "Sofía", false));

        when(roomRepository.findByCode(ROOM_CODE)).thenReturn(Optional.of(room));

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute(ROOM_CODE, "sess-5", new JoinRoomRequest("Mateo"))
        );

        assertEquals(RoomErrorCode.ROOM_FULL, ex.getErrorCode());
        verify(roomRepository, never()).save(any());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }
}
