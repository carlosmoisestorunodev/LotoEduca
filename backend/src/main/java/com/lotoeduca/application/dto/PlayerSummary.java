package com.lotoeduca.application.dto;

import com.lotoeduca.domain.model.Player;

public record PlayerSummary(
        String playerId,
        String name,
        boolean isHost,
        int markedCount
) {
    public static PlayerSummary from(Player player) {
        return new PlayerSummary(
                player.getPlayerId(),
                player.getName(),
                player.isHost(),
                player.getMarkedCount()
        );
    }
}
