package com.lotoeduca.domain.model;

import com.lotoeduca.domain.exception.InvalidDeckException;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public record Deck(
        String deckId,
        String title,
        String category,
        String language,
        List<Card> cards
) {
    public static final int EXPECTED_CARD_COUNT = 54;

    public Deck {
        if (deckId == null || deckId.isBlank()) {
            throw new InvalidDeckException("Deck 'deckId' must not be null or blank");
        }
        if (title == null || title.isBlank()) {
            throw new InvalidDeckException("Deck '" + deckId + "': 'title' must not be null or blank");
        }
        if (category == null || category.isBlank()) {
            throw new InvalidDeckException("Deck '" + deckId + "': 'category' must not be null or blank");
        }
        if (language == null || language.isBlank()) {
            throw new InvalidDeckException("Deck '" + deckId + "': 'language' must not be null or blank");
        }
        if (cards == null) {
            throw new InvalidDeckException("Deck '" + deckId + "': 'cards' must not be null");
        }
        if (cards.size() != EXPECTED_CARD_COUNT) {
            throw new InvalidDeckException(
                    "Deck '" + deckId + "' must contain exactly " + EXPECTED_CARD_COUNT
                            + " cards, but found " + cards.size()
            );
        }

        List<Card> immutableCards;
        try {
            immutableCards = List.copyOf(cards);
        } catch (NullPointerException ex) {
            throw new InvalidDeckException("Deck '" + deckId + "': 'cards' must not contain null entries", ex);
        }

        validateCardUniqueness(deckId, immutableCards);
        cards = immutableCards;
    }

    private static void validateCardUniqueness(String deckId, List<Card> cards) {
        Set<Integer> seenIds = new HashSet<>(EXPECTED_CARD_COUNT);
        Set<String> seenQuestions = new HashSet<>(EXPECTED_CARD_COUNT);
        Set<String> seenAnswers = new HashSet<>(EXPECTED_CARD_COUNT);

        for (Card card : cards) {
            if (!seenIds.add(card.id())) {
                throw new InvalidDeckException(
                        "Deck '" + deckId + "' contains duplicate card id: " + card.id()
                );
            }
            String normalizedQuestion = card.question().trim().toLowerCase(Locale.ROOT);
            if (!seenQuestions.add(normalizedQuestion)) {
                throw new InvalidDeckException(
                        "Deck '" + deckId + "' contains duplicate question: '" + card.question() + "'"
                );
            }
            String normalizedAnswer = card.answer().trim().toLowerCase(Locale.ROOT);
            if (!seenAnswers.add(normalizedAnswer)) {
                throw new InvalidDeckException(
                        "Deck '" + deckId + "' contains duplicate answer: '" + card.answer() + "'"
                );
            }
        }
    }

    public Optional<Card> findCardById(int cardId) {
        return cards.stream()
                .filter(card -> card.id() == cardId)
                .findFirst();
    }
}
