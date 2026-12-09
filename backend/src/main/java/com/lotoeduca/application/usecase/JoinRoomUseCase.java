package com.lotoeduca.application.usecase;

import com.lotoeduca.application.dto.JoinRoomRequest;
import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class JoinRoomUseCase {

    private final RoomRepository roomRepository;
    private final EventPublisher eventPublisher;

    public JoinRoomUseCase(RoomRepository roomRepository, EventPublisher eventPublisher) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "roomRepository must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
    }

    public WsEvent<RoomStatePayload> execute(String roomCode, String sessionId, JoinRoomRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }

        String normalizedCode = normalizeCode(roomCode);
        GameRoom room = roomRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new RoomDomainException(
                        RoomErrorCode.ROOM_NOT_FOUND,
                        "La sala '" + normalizedCode + "' no existe."
                ));

        Player guest = new Player(
                UUID.randomUUID().toString(),
                sessionId,
                request.playerName(),
                false
        );

        RoomStatePayload payload = room.withLock(() -> {
            room.addPlayer(guest);
            return RoomStatePayload.from(room);
        });

        roomRepository.save(room);

        WsEvent<RoomStatePayload> event = WsEvent.of(WsEventType.ROOM_STATE_UPDATED, payload);
        eventPublisher.publishToRoom(room.getRoomCode(), event);
        return event;
    }

    private static String normalizeCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            throw new RoomDomainException(RoomErrorCode.ROOM_NOT_FOUND, "El código de sala es obligatorio.");
        }
        return roomCode.trim().toUpperCase(Locale.ROOT);
    }
}
