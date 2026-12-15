package com.lotoeduca.application.dto;

public record CellMarkedPayload(
        String playerId,
        int cellIndex,
        int markedCount
) {
}
