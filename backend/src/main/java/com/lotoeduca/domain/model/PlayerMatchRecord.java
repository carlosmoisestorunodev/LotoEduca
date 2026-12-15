package com.lotoeduca.domain.model;

import java.util.Objects;

public record PlayerMatchRecord(
        String playerId,
        String playerName,
        int markedCount,
        PlayerOutcome outcome
) {
    public PlayerMatchRecord {
        Objects.requireNonNull(playerId, "playerId must not be null");
        Objects.requireNonNull(playerName, "playerName must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");
    }
}
