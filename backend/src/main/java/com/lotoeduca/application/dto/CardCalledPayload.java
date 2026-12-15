package com.lotoeduca.application.dto;

public record CardCalledPayload(
        int cardId,
        String question,
        int cardNumber,
        int totalCards,
        long timeLimitMs
) {
}
