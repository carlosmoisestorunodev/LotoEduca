package com.lotoeduca.infrastructure.websocket;

import com.lotoeduca.application.dto.CreateRoomRequest;
import com.lotoeduca.application.dto.ErrorPayload;
import com.lotoeduca.application.dto.JoinRoomRequest;
import com.lotoeduca.application.dto.MarkCellRequest;
import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.UpdateConfigRequest;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.CreateRoomUseCase;
import com.lotoeduca.application.usecase.JoinRoomUseCase;
import com.lotoeduca.application.usecase.LeaveRoomUseCase;
import com.lotoeduca.application.usecase.MarkCellUseCase;
import com.lotoeduca.application.usecase.RequestRematchUseCase;
import com.lotoeduca.application.usecase.StartGameUseCase;
import com.lotoeduca.application.usecase.UpdateRoomConfigUseCase;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.port.EventPublisher;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Controller;

@Controller
public class RoomWebSocketController {

    private static final String USER_ROOM_QUEUE = "/queue/room";

    private final CreateRoomUseCase createRoomUseCase;
    private final JoinRoomUseCase joinRoomUseCase;
    private final UpdateRoomConfigUseCase updateRoomConfigUseCase;
    private final StartGameUseCase startGameUseCase;
    private final MarkCellUseCase markCellUseCase;
    private final RequestRematchUseCase requestRematchUseCase;
    private final LeaveRoomUseCase leaveRoomUseCase;
    private final EventPublisher eventPublisher;

    public RoomWebSocketController(
            CreateRoomUseCase createRoomUseCase,
            JoinRoomUseCase joinRoomUseCase,
            UpdateRoomConfigUseCase updateRoomConfigUseCase,
            StartGameUseCase startGameUseCase,
            MarkCellUseCase markCellUseCase,
            RequestRematchUseCase requestRematchUseCase,
            LeaveRoomUseCase leaveRoomUseCase,
            EventPublisher eventPublisher
    ) {
        this.createRoomUseCase = createRoomUseCase;
        this.joinRoomUseCase = joinRoomUseCase;
        this.updateRoomConfigUseCase = updateRoomConfigUseCase;
        this.startGameUseCase = startGameUseCase;
        this.markCellUseCase = markCellUseCase;
        this.requestRematchUseCase = requestRematchUseCase;
        this.leaveRoomUseCase = leaveRoomUseCase;
        this.eventPublisher = eventPublisher;
    }

    @MessageMapping("/room/create")
    public void createRoom(
            @Payload CreateRoomRequest request,
            SimpMessageHeaderAccessor headerAccessor
    ) {
        String sessionId = requireSessionId(headerAccessor);
        WsEvent<RoomStatePayload> event = createRoomUseCase.execute(sessionId, request);
        // Also deliver privately to the host so they receive the generated roomCode immediately
        eventPublisher.publishToSession(sessionId, USER_ROOM_QUEUE, event);
    }

    @MessageMapping("/room/{roomCode}/join")
    public void joinRoom(
            @DestinationVariable String roomCode,
            @Payload JoinRoomRequest request,
            SimpMessageHeaderAccessor headerAccessor
    ) {
        String sessionId = requireSessionId(headerAccessor);
        joinRoomUseCase.execute(roomCode, sessionId, request);
    }

    @MessageMapping("/room/{roomCode}/config")
    public void updateConfig(
            @DestinationVariable String roomCode,
            @Payload UpdateConfigRequest request,
            SimpMessageHeaderAccessor headerAccessor
    ) {
        String sessionId = requireSessionId(headerAccessor);
        updateRoomConfigUseCase.execute(roomCode, sessionId, request);
    }

    @MessageMapping("/room/{roomCode}/start")
    public void startGame(
            @DestinationVariable String roomCode,
            SimpMessageHeaderAccessor headerAccessor
    ) {
        String sessionId = requireSessionId(headerAccessor);
        startGameUseCase.execute(roomCode, sessionId);
    }

    @MessageMapping("/room/{roomCode}/mark")
    public void markCell(
            @DestinationVariable String roomCode,
            @Payload MarkCellRequest request,
            SimpMessageHeaderAccessor headerAccessor
    ) {
        String sessionId = requireSessionId(headerAccessor);
        markCellUseCase.execute(roomCode, sessionId, request);
    }

    @MessageMapping("/room/{roomCode}/rematch")
    public void requestRematch(
            @DestinationVariable String roomCode,
            SimpMessageHeaderAccessor headerAccessor
    ) {
        String sessionId = requireSessionId(headerAccessor);
        requestRematchUseCase.execute(roomCode, sessionId);
    }

    @MessageMapping("/room/{roomCode}/leave")
    public void leaveRoom(
            @DestinationVariable String roomCode,
            SimpMessageHeaderAccessor headerAccessor
    ) {
        String sessionId = requireSessionId(headerAccessor);
        leaveRoomUseCase.execute(roomCode, sessionId);
    }

    @MessageExceptionHandler(RoomDomainException.class)
    public void handleRoomDomainException(
            RoomDomainException ex,
            SimpMessageHeaderAccessor headerAccessor
    ) {
        String sessionId = headerAccessor != null ? headerAccessor.getSessionId() : null;
        WsEvent<ErrorPayload> errorEvent = WsEvent.of(
                WsEventType.ERROR,
                new ErrorPayload(ex.getErrorCode().name(), ex.getMessage())
        );
        eventPublisher.publishErrorToSession(sessionId, errorEvent);
    }

    @MessageExceptionHandler(IllegalArgumentException.class)
    public void handleIllegalArgumentException(
            IllegalArgumentException ex,
            SimpMessageHeaderAccessor headerAccessor
    ) {
        String sessionId = headerAccessor != null ? headerAccessor.getSessionId() : null;
        WsEvent<ErrorPayload> errorEvent = WsEvent.of(
                WsEventType.ERROR,
                new ErrorPayload("INVALID_REQUEST", ex.getMessage())
        );
        eventPublisher.publishErrorToSession(sessionId, errorEvent);
    }

    private static String requireSessionId(SimpMessageHeaderAccessor headerAccessor) {
        if (headerAccessor == null || headerAccessor.getSessionId() == null || headerAccessor.getSessionId().isBlank()) {
            throw new IllegalArgumentException("No se pudo identificar la sesión WebSocket del cliente.");
        }
        return headerAccessor.getSessionId();
    }
}
