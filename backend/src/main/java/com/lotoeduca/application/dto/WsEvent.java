package com.lotoeduca.application.dto;

import java.time.Instant;
import java.util.Objects;

public record WsEvent<T>(
        String type,
        Instant timestamp,
        T payload
) {
    public WsEvent {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
    }

    public static <T> WsEvent<T> of(String type, T payload) {
        return new WsEvent<>(type, Instant.now(), payload);
    }
}
