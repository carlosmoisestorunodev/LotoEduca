package com.lotoeduca.application.usecase;

import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.LeaveRoomResult;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;

import java.util.Locale;
import java.util.Objects;

public class LeaveRoomUseCase {

    private final RoomRepository roomRepository;
    private final EventPublisher eventPublisher;
    private final RoomSchedulerPort roomSchedulerPort;

    public LeaveRoomUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort
    ) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "roomRepository must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.roomSchedulerPort = Objects.requireNonNull(roomSchedulerPort, "roomSchedulerPort must not be null");
    }

    public LeaveRoomResult execute(String roomCode, String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }

        String normalizedCode = normalizeCode(roomCode);
        GameRoom room = roomRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new RoomDomainException(
                        RoomErrorCode.ROOM_NOT_FOUND,
                        "La sala '" + normalizedCode + "' no existe."
                ));

        LeaveRoomResult result = room.leaveRoom(sessionId);
        roomRepository.unbindSession(sessionId);

        try {
            if (result.newStatus() == RoomStatus.CLOSED) {
                roomRepository.deleteByCode(normalizedCode);
            } else {
                roomRepository.save(room);
                if (result.opponentAbandonedWin()) {
                    eventPublisher.publishToRoom(
                            normalizedCode,
                            WsEvent.of(
                                    WsEventType.GAME_OVER,
                                    GameOverPayload.opponentAbandoned(
                                            result.winnerId(),
                                            result.winnerName(),
                                            result.standings()
                                    )
                            )
                    );
                } else {
                    eventPublisher.publishToRoom(
                            normalizedCode,
                            WsEvent.of(WsEventType.ROOM_STATE_UPDATED, RoomStatePayload.from(room))
                    );
                }
            }
        } finally {
            if (result.shouldCancelScheduler()) {
                roomSchedulerPort.cancel(normalizedCode);
            }
        }

        return result;
    }

    private static String normalizeCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            throw new RoomDomainException(RoomErrorCode.ROOM_NOT_FOUND, "El código de sala es obligatorio.");
        }
        return roomCode.trim().toUpperCase(Locale.ROOT);
    }
}
