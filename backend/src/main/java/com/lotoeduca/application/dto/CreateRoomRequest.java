package com.lotoeduca.application.dto;

public record CreateRoomRequest(
        String playerName,
        String deckId,
        Integer intervalSeconds
) {
}
