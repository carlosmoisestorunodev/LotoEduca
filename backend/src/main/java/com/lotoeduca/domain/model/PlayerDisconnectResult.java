package com.lotoeduca.domain.model;

import java.util.Objects;

public record PlayerDisconnectResult(
        boolean removed,
        RoomStatus previousStatus,
        RoomStatus newStatus,
        boolean hostMigrated,
        boolean shouldCancelScheduler,
        boolean insufficientPlayersGameOver
) {
    public PlayerDisconnectResult {
        Objects.requireNonNull(previousStatus, "previousStatus must not be null");
        Objects.requireNonNull(newStatus, "newStatus must not be null");
    }

    public static PlayerDisconnectResult notFound(RoomStatus currentStatus) {
        return new PlayerDisconnectResult(false, currentStatus, currentStatus, false, false, false);
    }
}
