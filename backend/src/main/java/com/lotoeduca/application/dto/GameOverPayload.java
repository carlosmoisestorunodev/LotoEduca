package com.lotoeduca.application.dto;

import com.lotoeduca.domain.model.PlayerMatchRecord;

import java.util.List;

public record GameOverPayload(
        String reason,
        String winnerId,
        String winnerName,
        List<Integer> winningLine,
        List<PlayerMatchRecord> standings
) {
    public static final String REASON_WINNER_FOUND = "WINNER_FOUND";
    public static final String REASON_DECK_EXHAUSTED = "DECK_EXHAUSTED";
    public static final String REASON_INSUFFICIENT_PLAYERS = "INSUFFICIENT_PLAYERS";
    public static final String REASON_OPPONENT_ABANDONED = "OPPONENT_ABANDONED";

    public GameOverPayload {
        winningLine = winningLine == null ? null : List.copyOf(winningLine);
        standings = standings == null ? List.of() : List.copyOf(standings);
    }

    public static GameOverPayload winnerFound(
            String winnerId,
            String winnerName,
            List<Integer> winningLine
    ) {
        return winnerFound(winnerId, winnerName, winningLine, List.of());
    }

    public static GameOverPayload winnerFound(
            String winnerId,
            String winnerName,
            List<Integer> winningLine,
            List<PlayerMatchRecord> standings
    ) {
        return new GameOverPayload(REASON_WINNER_FOUND, winnerId, winnerName, winningLine, standings);
    }

    public static GameOverPayload deckExhausted() {
        return deckExhausted(List.of());
    }

    public static GameOverPayload deckExhausted(List<PlayerMatchRecord> standings) {
        return new GameOverPayload(REASON_DECK_EXHAUSTED, null, null, null, standings);
    }

    public static GameOverPayload insufficientPlayers() {
        return insufficientPlayers(List.of());
    }

    public static GameOverPayload insufficientPlayers(List<PlayerMatchRecord> standings) {
        return new GameOverPayload(REASON_INSUFFICIENT_PLAYERS, null, null, List.of(), standings);
    }

    public static GameOverPayload opponentAbandoned(
            String winnerId,
            String winnerName,
            List<PlayerMatchRecord> standings
    ) {
        return new GameOverPayload(REASON_OPPONENT_ABANDONED, winnerId, winnerName, List.of(), standings);
    }
}
