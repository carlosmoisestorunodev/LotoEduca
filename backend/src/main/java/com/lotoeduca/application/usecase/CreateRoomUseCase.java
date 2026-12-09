package com.lotoeduca.application.usecase;

import com.lotoeduca.application.dto.CreateRoomRequest;
import com.lotoeduca.application.dto.RoomStatePayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomCodeGenerator;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.port.DeckProvider;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;

import java.util.Objects;
import java.util.UUID;

public class CreateRoomUseCase {

    private static final int MAX_CODE_GENERATION_ATTEMPTS = 20;

    private final RoomRepository roomRepository;
    private final EventPublisher eventPublisher;
    private final RoomCodeGenerator codeGenerator;
    private final DeckProvider deckProvider;

    public CreateRoomUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomCodeGenerator codeGenerator,
            DeckProvider deckProvider
    ) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "roomRepository must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.codeGenerator = Objects.requireNonNull(codeGenerator, "codeGenerator must not be null");
        this.deckProvider = Objects.requireNonNull(deckProvider, "deckProvider must not be null");
    }

    public WsEvent<RoomStatePayload> execute(String sessionId, CreateRoomRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }

        String deckId = validateAndNormalizeDeckId(request.deckId());
        String roomCode = generateUniqueCode();
        Player host = new Player(
                UUID.randomUUID().toString(),
                sessionId,
                request.playerName(),
                true
        );

        GameRoom room = new GameRoom(
                roomCode,
                deckId,
                request.intervalSeconds(),
                host
        );

        roomRepository.save(room);

        WsEvent<RoomStatePayload> event = WsEvent.of(
                WsEventType.ROOM_STATE_UPDATED,
                RoomStatePayload.from(room)
        );
        eventPublisher.publishToRoom(room.getRoomCode(), event);
        return event;
    }

    private String validateAndNormalizeDeckId(String deckId) {
        if (deckId == null || deckId.isBlank()) {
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

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_CODE_GENERATION_ATTEMPTS; attempt++) {
            String candidate = codeGenerator.generate();
            if (!roomRepository.existsByCode(candidate)) {
                return candidate;
            }
        }
        throw new RoomDomainException(
                RoomErrorCode.CODE_GENERATION_FAILED,
                "No se pudo generar un código de sala único. Intenta nuevamente."
        );
    }
}
