package com.lotoeduca.application.usecase;

import com.lotoeduca.application.dto.CellMarkedPayload;
import com.lotoeduca.application.dto.ErrorPayload;
import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.MarkCellRequest;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.MarkCellResult;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;
import com.lotoeduca.domain.service.WinConditionValidator;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public class MarkCellUseCase {

    private final RoomRepository roomRepository;
    private final EventPublisher eventPublisher;
    private final RoomSchedulerPort roomSchedulerPort;
    private final WinConditionValidator winConditionValidator;

    public MarkCellUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort,
            WinConditionValidator winConditionValidator
    ) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "roomRepository must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.roomSchedulerPort = Objects.requireNonNull(roomSchedulerPort, "roomSchedulerPort must not be null");
        this.winConditionValidator = Objects.requireNonNull(winConditionValidator, "winConditionValidator must not be null");
    }

    public Optional<MarkCellResult> execute(String roomCode, String sessionId, MarkCellRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }

        int cellIndex = request.cellIndex();
        try {
            String normalizedCode = normalizeCode(roomCode);
            GameRoom room = roomRepository.findByCode(normalizedCode)
                    .orElseThrow(() -> new RoomDomainException(
                            RoomErrorCode.ROOM_NOT_FOUND,
                            "La sala '" + normalizedCode + "' no existe."
                    ));

            MarkCellResult result = room.markCell(sessionId, cellIndex, winConditionValidator);

            if (result.isWinner()) {
                try {
                    roomRepository.save(room);
                    publishCellMarked(normalizedCode, result);
                    eventPublisher.publishToRoom(
                            normalizedCode,
                            WsEvent.of(
                                    WsEventType.GAME_OVER,
                                    GameOverPayload.winnerFound(
                                            result.playerId(),
                                            result.playerName(),
                                            result.winningLine(),
                                            room.buildStandings(result.playerId())
                                    )
                            )
                    );
                } finally {
                    roomSchedulerPort.cancel(normalizedCode);
                }
            } else {
                roomRepository.save(room);
                publishCellMarked(normalizedCode, result);
            }

            return Optional.of(result);
        } catch (RoomDomainException ex) {
            WsEvent<ErrorPayload> errorEvent = WsEvent.of(
                    WsEventType.ERROR,
                    new ErrorPayload(ex.getErrorCode().name(), ex.getMessage(), cellIndex)
            );
            eventPublisher.publishErrorToSession(sessionId, errorEvent);
            return Optional.empty();
        }
    }

    private void publishCellMarked(String roomCode, MarkCellResult result) {
        CellMarkedPayload payload = new CellMarkedPayload(
                result.playerId(),
                result.cellIndex(),
                result.markedCount()
        );
        eventPublisher.publishToRoom(roomCode, WsEvent.of(WsEventType.CELL_MARKED, payload));
    }

    private static String normalizeCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            throw new RoomDomainException(RoomErrorCode.ROOM_NOT_FOUND, "El código de sala es obligatorio.");
        }
        return roomCode.trim().toUpperCase(Locale.ROOT);
    }
}
