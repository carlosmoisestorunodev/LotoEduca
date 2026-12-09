package com.lotoeduca.application.usecase;

import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.UpdateConfigRequest;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.port.DeckProvider;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;

import java.util.Locale;
import java.util.Objects;

public class UpdateRoomConfigUseCase {

    private final RoomRepository roomRepository;
    private final EventPublisher eventPublisher;
    private final DeckProvider deckProvider;

    public UpdateRoomConfigUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            DeckProvider deckProvider
    ) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "roomRepository must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.deckProvider = Objects.requireNonNull(deckProvider, "deckProvider must not be null");
    }

    public WsEvent<RoomStatePayload> execute(String roomCode, String sessionId, UpdateConfigRequest request) {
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

        RoomStatePayload payload = room.withLock(() -> {
            if (!room.isHost(sessionId)) {
                throw new RoomDomainException(
                        RoomErrorCode.NOT_HOST,
                        "Solo el anfitrión puede modificar la configuración de la sala."
                );
            }
            String validatedDeckId = validateDeckIfPresent(request.deckId());
            room.updateConfig(sessionId, validatedDeckId, request.intervalSeconds());
            return RoomStatePayload.from(room);
        });

        roomRepository.save(room);

        WsEvent<RoomStatePayload> event = WsEvent.of(WsEventType.ROOM_STATE_UPDATED, payload);
        eventPublisher.publishToRoom(room.getRoomCode(), event);
        return event;
    }

    private String validateDeckIfPresent(String deckId) {
        if (deckId == null) {
            return null;
        }
        if (deckId.isBlank()) {
            throw new RoomDomainException(RoomErrorCode.INVALID_DECK_ID, "El deckId es obligatorio.");
        }
        String normalizedDeckId = deckId.trim();
        if (!deckProvider.existsById(normalizedDeckId)) {
            throw new RoomDomainException(
                    RoomErrorCode.DECK_NOT_FOUND,
                    "La temática '" + normalizedDeckId + "' no existe."
            );
        }
        return normalizedDeckId;
    }

    private static String normalizeCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            throw new RoomDomainException(RoomErrorCode.ROOM_NOT_FOUND, "El código de sala es obligatorio.");
        }
        return roomCode.trim().toUpperCase(Locale.ROOT);
    }
}
