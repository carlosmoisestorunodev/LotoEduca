package com.lotoeduca.application.dto;

public record UpdateConfigRequest(
        String deckId,
        Integer intervalSeconds
) {
}
