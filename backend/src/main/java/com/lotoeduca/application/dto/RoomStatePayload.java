package com.lotoeduca.application.dto;

import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.RoomStatus;

import java.util.List;

public record RoomStatePayload(
        String roomCode,
        RoomStatus status,
        String deckId,
        int intervalSeconds,
        List<PlayerSummary> players
) {
    public RoomStatePayload {
        players = players == null ? List.of() : List.copyOf(players);
    }

    public static RoomStatePayload from(GameRoom room) {
        return room.withLock(() -> new RoomStatePayload(
                room.getRoomCode(),
                room.getStatus(),
                room.getDeckId(),
                room.getIntervalSeconds(),
                room.getPlayers().stream()
                        .map(PlayerSummary::from)
                        .toList()
        ));
    }
}
