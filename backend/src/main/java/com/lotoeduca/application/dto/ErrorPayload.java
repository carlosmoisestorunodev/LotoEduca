package com.lotoeduca.application.dto;

public record ErrorPayload(
        String code,
        String message
) {
}
