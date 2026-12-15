package com.lotoeduca.application.usecase;

import com.lotoeduca.application.dto.BoardAssignedPayload;
import com.lotoeduca.application.dto.GameCountdownPayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.model.Board4x4;
import com.lotoeduca.domain.model.Deck;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.RoomErrorCode;
import com.lotoeduca.domain.port.DeckProvider;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;
import com.lotoeduca.domain.service.BoardGenerator;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class StartGameUseCase {

    public static final int COUNTDOWN_SECONDS = 3;
    public static final long COUNTDOWN_DELAY_MS = COUNTDOWN_SECONDS * 1000L;
    public static final String USER_BOARD_QUEUE = "/queue/board";

    private final RoomRepository roomRepository;
    private final DeckProvider deckProvider;
    private final BoardGenerator boardGenerator;
    private final EventPublisher eventPublisher;
    private final RoomSchedulerPort roomSchedulerPort;
    private final DealNextCardUseCase dealNextCardUseCase;

    public StartGameUseCase(
            RoomRepository roomRepository,
            DeckProvider deckProvider,
            BoardGenerator boardGenerator,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort,
            DealNextCardUseCase dealNextCardUseCase
    ) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "roomRepository must not be null");
        this.deckProvider = Objects.requireNonNull(deckProvider, "deckProvider must not be null");
        this.boardGenerator = Objects.requireNonNull(boardGenerator, "boardGenerator must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.roomSchedulerPort = Objects.requireNonNull(roomSchedulerPort, "roomSchedulerPort must not be null");
        this.dealNextCardUseCase = Objects.requireNonNull(dealNextCardUseCase, "dealNextCardUseCase must not be null");
    }

    public void execute(String roomCode, String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }
        String normalizedCode = normalizeCode(roomCode);

        GameRoom room = roomRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new RoomDomainException(
                        RoomErrorCode.ROOM_NOT_FOUND,
                        "La sala '" + normalizedCode + "' no existe."
                ));

        Deck deck = deckProvider.findById(room.getDeckId())
                .orElseThrow(() -> new RoomDomainException(
                        RoomErrorCode.DECK_NOT_FOUND,
                        "La temática '" + room.getDeckId() + "' no existe."
                ));

        Map<String, Board4x4> boardsBySessionId = room.startCountdown(sessionId, deck, boardGenerator);
        roomRepository.save(room);

        for (Map.Entry<String, Board4x4> entry : boardsBySessionId.entrySet()) {
            WsEvent<BoardAssignedPayload> boardEvent = WsEvent.of(
                    WsEventType.BOARD_ASSIGNED,
                    BoardAssignedPayload.from(normalizedCode, entry.getValue())
            );
            eventPublisher.publishToSession(entry.getKey(), USER_BOARD_QUEUE, boardEvent);
        }

        eventPublisher.publishToRoom(
                normalizedCode,
                WsEvent.of(WsEventType.GAME_COUNTDOWN, new GameCountdownPayload(COUNTDOWN_SECONDS))
        );

        roomSchedulerPort.scheduleOneShot(
                normalizedCode,
                COUNTDOWN_DELAY_MS,
                () -> beginPlaying(normalizedCode)
        );
    }

    private void beginPlaying(String roomCode) {
        roomRepository.findByCode(roomCode).ifPresent(room -> {
            if (!room.startPlaying()) {
                return;
            }
            roomRepository.save(room);
            roomSchedulerPort.scheduleAtFixedRate(
                    roomCode,
                    room.getIntervalSeconds(),
                    () -> dealNextCardUseCase.execute(roomCode)
            );
        });
    }

    private static String normalizeCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            throw new RoomDomainException(RoomErrorCode.ROOM_NOT_FOUND, "El código de sala es obligatorio.");
        }
        return roomCode.trim().toUpperCase(Locale.ROOT);
    }
}
