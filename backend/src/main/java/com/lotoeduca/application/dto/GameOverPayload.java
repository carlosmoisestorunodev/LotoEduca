package com.lotoeduca.application.dto;

import java.util.List;

public record GameOverPayload(
        String reason,
        String winnerId,
        String winnerName,
        List<Integer> winningLine
) {
    public static final String REASON_WINNER_FOUND = "WINNER_FOUND";
    public static final String REASON_DECK_EXHAUSTED = "DECK_EXHAUSTED";
    public static final String REASON_INSUFFICIENT_PLAYERS = "INSUFFICIENT_PLAYERS";

    public GameOverPayload {
        winningLine = winningLine == null ? null : List.copyOf(winningLine);
    }

    public static GameOverPayload winnerFound(String winnerId, String winnerName, List<Integer> winningLine) {
        return new GameOverPayload(REASON_WINNER_FOUND, winnerId, winnerName, winningLine);
    }

    public static GameOverPayload deckExhausted() {
        return new GameOverPayload(REASON_DECK_EXHAUSTED, null, null, null);
    }

    public static GameOverPayload insufficientPlayers() {
        return new GameOverPayload(REASON_INSUFFICIENT_PLAYERS, null, null, List.of());
    }
}
