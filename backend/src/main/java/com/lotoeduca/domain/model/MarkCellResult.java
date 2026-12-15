package com.lotoeduca.domain.model;

import java.util.List;

public record MarkCellResult(
        String playerId,
        String playerName,
        int cellIndex,
        int markedCount,
        List<Integer> winningLine
) {
    public MarkCellResult {
        winningLine = winningLine == null ? null : List.copyOf(winningLine);
    }

    public boolean isWinner() {
        return winningLine != null && !winningLine.isEmpty();
    }
}
