package com.lotoeduca.application;

import com.lotoeduca.application.dto.CreateRoomRequest;
import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.CreateRoomUseCase;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.RoomCodeGenerator;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.port.DeckProvider;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateRoomUseCaseTest {

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private RoomCodeGenerator codeGenerator;

    @Mock
    private DeckProvider deckProvider;

    private CreateRoomUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new CreateRoomUseCase(roomRepository, eventPublisher, codeGenerator, deckProvider);
    }

    @Test
    void shouldGenerateUniqueSixCharCodeRetryingOnCollisionAndPublishRoomState() {
        when(deckProvider.existsById("math-multiplication")).thenReturn(true);
        when(codeGenerator.generate()).thenReturn("A7K9M2", "B8P4Q3");
        when(roomRepository.existsByCode("A7K9M2")).thenReturn(true);
        when(roomRepository.existsByCode("B8P4Q3")).thenReturn(false);
        when(roomRepository.save(any(GameRoom.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateRoomRequest request = new CreateRoomRequest("Carlos", "math-multiplication", 4);
        WsEvent<RoomStatePayload> event = useCase.execute("sess-host", request);

        assertEquals(WsEventType.ROOM_STATE_UPDATED, event.type());
        assertNotNull(event.timestamp());
        assertEquals("B8P4Q3", event.payload().roomCode());
        assertEquals(6, event.payload().roomCode().length());
        assertEquals(RoomStatus.WAITING_FOR_PLAYERS, event.payload().status());
        assertEquals("math-multiplication", event.payload().deckId());
        assertEquals(4, event.payload().intervalSeconds());
        assertEquals(1, event.payload().players().size());
        assertEquals("Carlos", event.payload().players().getFirst().name());
        assertTrue(event.payload().players().getFirst().isHost());

        verify(codeGenerator, times(2)).generate();
        verify(roomRepository).save(any(GameRoom.class));
        verify(eventPublisher).publishToRoom(eq("B8P4Q3"), eq(event));
    }

    @Test
    void shouldRejectInvalidIntervalWhenCreatingRoom() {
        when(deckProvider.existsById("math-multiplication")).thenReturn(true);
        when(codeGenerator.generate()).thenReturn("C5R7T9");
        when(roomRepository.existsByCode("C5R7T9")).thenReturn(false);

        CreateRoomRequest request = new CreateRoomRequest("Carlos", "math-multiplication", 6);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute("sess-host", request)
        );

        assertEquals(RoomErrorCode.INVALID_INTERVAL, ex.getErrorCode());
        verify(roomRepository, never()).save(any());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }

    @Test
    void shouldRejectNonExistentDeckWhenCreatingRoom() {
        when(deckProvider.existsById("unknown-deck")).thenReturn(false);

        CreateRoomRequest request = new CreateRoomRequest("Carlos", "unknown-deck", 4);

        RoomDomainException ex = assertThrows(
                RoomDomainException.class,
                () -> useCase.execute("sess-host", request)
        );

        assertEquals(RoomErrorCode.DECK_NOT_FOUND, ex.getErrorCode());
        verify(roomRepository, never()).save(any());
        verify(eventPublisher, never()).publishToRoom(any(), any());
    }
}
