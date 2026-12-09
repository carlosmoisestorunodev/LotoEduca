package com.lotoeduca.domain.model;

import com.lotoeduca.domain.exception.InvalidDeckException;

public record Card(
        int id,
        String question,
        String answer
) {
    public Card {
        if (id < 1 || id > Deck.EXPECTED_CARD_COUNT) {
            throw new InvalidDeckException(
                    "Card id must be between 1 and " + Deck.EXPECTED_CARD_COUNT + ", got: " + id
            );
        }
        if (question == null || question.isBlank()) {
            throw new InvalidDeckException("Card question must not be null or blank (card id: " + id + ")");
        }
        if (answer == null || answer.isBlank()) {
            throw new InvalidDeckException("Card answer must not be null or blank (card id: " + id + ")");
        }
    }
}
