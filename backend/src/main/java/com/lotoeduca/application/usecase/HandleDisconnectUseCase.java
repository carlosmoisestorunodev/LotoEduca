package com.lotoeduca.application.usecase;

import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.PlayerDisconnectResult;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;

import java.util.Objects;
import java.util.Optional;

public class HandleDisconnectUseCase {

    private final RoomRepository roomRepository;
    private final EventPublisher eventPublisher;
    private final RoomSchedulerPort roomSchedulerPort;

    public HandleDisconnectUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort
    ) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "roomRepository must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.roomSchedulerPort = Objects.requireNonNull(roomSchedulerPort, "roomSchedulerPort must not be null");
    }

    public void execute(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }

        Optional<GameRoom> maybeRoom = roomRepository.findBySessionId(sessionId);
        if (maybeRoom.isEmpty()) {
            return;
        }

        GameRoom room = maybeRoom.get();
        PlayerDisconnectResult result = room.removePlayerBySessionId(sessionId);
        if (!result.removed()) {
            return;
        }

        String roomCode = room.getRoomCode();
        try {
            if (result.newStatus() == RoomStatus.CLOSED) {
                roomRepository.deleteByCode(roomCode);
            } else {
                roomRepository.save(room);
                if (result.insufficientPlayersGameOver()) {
                    eventPublisher.publishToRoom(
                            roomCode,
                            WsEvent.of(WsEventType.GAME_OVER, GameOverPayload.insufficientPlayers(room.buildStandings(null)))
                    );
                } else if (result.newStatus() == RoomStatus.WAITING_FOR_PLAYERS
                        || result.newStatus() == RoomStatus.PLAYING) {
                    eventPublisher.publishToRoom(
                            roomCode,
                            WsEvent.of(WsEventType.ROOM_STATE_UPDATED, RoomStatePayload.from(room))
                    );
                }
            }
        } finally {
            if (result.shouldCancelScheduler()) {
                roomSchedulerPort.cancel(roomCode);
            }
        }
    }
}
