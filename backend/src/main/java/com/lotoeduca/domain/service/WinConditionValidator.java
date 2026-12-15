package com.lotoeduca.domain.service;

import com.lotoeduca.domain.model.Board4x4;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class WinConditionValidator {

    public static final List<List<Integer>> WINNING_LINES = List.of(
            // 4 rows
            List.of(0, 1, 2, 3),
            List.of(4, 5, 6, 7),
            List.of(8, 9, 10, 11),
            List.of(12, 13, 14, 15),
            // 4 columns
            List.of(0, 4, 8, 12),
            List.of(1, 5, 9, 13),
            List.of(2, 6, 10, 14),
            List.of(3, 7, 11, 15),
            // 2 diagonals
            List.of(0, 5, 10, 15),
            List.of(3, 6, 9, 12)
    );

    public Optional<List<Integer>> findWinningLine(Board4x4 board) {
        Objects.requireNonNull(board, "board must not be null");

        for (List<Integer> line : WINNING_LINES) {
            boolean complete = true;
            for (int cellIndex : line) {
                if (!board.getCell(cellIndex).isMarked()) {
                    complete = false;
                    break;
                }
            }
            if (complete) {
                return Optional.of(line);
            }
        }
        return Optional.empty();
    }
}
