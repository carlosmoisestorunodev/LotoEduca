package com.lotoeduca.application.dto;

public record ErrorPayload(
        String code,
        String message,
        Integer cellIndex
) {
    public ErrorPayload(String code, String message) {
        this(code, message, null);
    }
}
