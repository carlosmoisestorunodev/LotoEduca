package com.lotoeduca.domain.model;

import java.util.List;
import java.util.Objects;

public record LeaveRoomResult(
        RoomStatus previousStatus,
        RoomStatus newStatus,
        boolean hostMigrated,
        boolean shouldCancelScheduler,
        boolean opponentAbandonedWin,
        String winnerId,
        String winnerName,
        List<PlayerMatchRecord> standings
) {
    public LeaveRoomResult {
        Objects.requireNonNull(previousStatus, "previousStatus must not be null");
        Objects.requireNonNull(newStatus, "newStatus must not be null");
        standings = standings == null ? List.of() : List.copyOf(standings);
    }
}
