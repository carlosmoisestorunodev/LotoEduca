package com.lotoeduca.domain.model;

import java.util.Objects;

public record DrawnCard(
        Card card,
        int cardNumber,
        int totalCards,
        long timeLimitMs
) {
    public DrawnCard {
        Objects.requireNonNull(card, "card must not be null");
    }
}
