package com.lotoeduca.domain.model;

import java.util.Objects;

public record DrawCardResult(
        Outcome outcome,
        DrawnCard drawnCard
) {
    public enum Outcome {
        CARD_DRAWN,
        DECK_EXHAUSTED,
        NOT_PLAYING
    }

    public DrawCardResult {
        Objects.requireNonNull(outcome, "outcome must not be null");
    }

    public static DrawCardResult cardDrawn(DrawnCard drawnCard) {
        return new DrawCardResult(Outcome.CARD_DRAWN, Objects.requireNonNull(drawnCard, "drawnCard must not be null"));
    }

    public static DrawCardResult deckExhausted() {
        return new DrawCardResult(Outcome.DECK_EXHAUSTED, null);
    }

    public static DrawCardResult notPlaying() {
        return new DrawCardResult(Outcome.NOT_PLAYING, null);
    }
}
