package com.lotoeduca.application.usecase;

import com.lotoeduca.application.dto.CardCalledPayload;
import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.model.DrawCardResult;
import com.lotoeduca.domain.model.DrawnCard;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public class DealNextCardUseCase {

    private final RoomRepository roomRepository;
    private final EventPublisher eventPublisher;
    private final RoomSchedulerPort roomSchedulerPort;

    public DealNextCardUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort
    ) {
        this.roomRepository = Objects.requireNonNull(roomRepository, "roomRepository must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.roomSchedulerPort = Objects.requireNonNull(roomSchedulerPort, "roomSchedulerPort must not be null");
    }

    public void execute(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            return;
        }
        String normalizedCode = roomCode.trim().toUpperCase(Locale.ROOT);
        Optional<GameRoom> maybeRoom = roomRepository.findByCode(normalizedCode);
        if (maybeRoom.isEmpty()) {
            roomSchedulerPort.cancel(normalizedCode);
            return;
        }

        GameRoom room = maybeRoom.get();
        DrawCardResult result = room.drawNextCard();

        switch (result.outcome()) {
            case CARD_DRAWN -> {
                DrawnCard drawn = result.drawnCard();
                roomRepository.save(room);
                CardCalledPayload payload = new CardCalledPayload(
                        drawn.card().id(),
                        drawn.card().question(),
                        drawn.cardNumber(),
                        drawn.totalCards(),
                        drawn.timeLimitMs()
                );
                eventPublisher.publishToRoom(
                        normalizedCode,
                        WsEvent.of(WsEventType.CARD_CALLED, payload)
                );
            }
            case DECK_EXHAUSTED -> {
                try {
                    roomRepository.save(room);
                    eventPublisher.publishToRoom(
                            normalizedCode,
                            WsEvent.of(WsEventType.GAME_OVER, GameOverPayload.deckExhausted(room.buildStandings(null)))
                    );
                } finally {
                    roomSchedulerPort.cancel(normalizedCode);
                }
            }
            case NOT_PLAYING -> {
                // Stale scheduled tick after room already finished/closed: ignore safely
            }
        }
    }
}
