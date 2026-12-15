package com.lotoeduca.application.usecase;

import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;

import java.util.Locale;
import java.util.Objects;

public class RequestRematchUseCase {

    private final RoomRepository roomRepository;
    private final EventPublisher eventPublisher;

    public RequestRematchUseCase(RoomRepository roomRepository, EventPublisher eventPublisher) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "roomRepository must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
    }

    public WsEvent<RoomStatePayload> execute(String roomCode, String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }

        String normalizedCode = normalizeCode(roomCode);
        GameRoom room = roomRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new RoomDomainException(
                        RoomErrorCode.ROOM_NOT_FOUND,
                        "La sala '" + normalizedCode + "' no existe."
                ));

        RoomStatePayload payload = room.withLock(() -> {
            if (!room.hasPlayerSession(sessionId)) {
                throw new RoomDomainException(
                        RoomErrorCode.PLAYER_NOT_IN_ROOM,
                        "El jugador no pertenece a esta sala."
                );
            }
            room.resetToLobby();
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
