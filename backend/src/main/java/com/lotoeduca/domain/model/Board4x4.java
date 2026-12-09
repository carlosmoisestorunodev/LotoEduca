package com.lotoeduca.domain.model;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class Board4x4 {

    public static final int GRID_SIZE = 4;
    public static final int TOTAL_CELLS = GRID_SIZE * GRID_SIZE;

    private final List<BoardCell> cells;

    public Board4x4(List<BoardCell> cells) {
        Objects.requireNonNull(cells, "cells must not be null");
        if (cells.size() != TOTAL_CELLS) {
            throw new IllegalArgumentException(
                    "Board4x4 must contain exactly " + TOTAL_CELLS + " cells, got: " + cells.size()
            );
        }

        List<BoardCell> copy = List.copyOf(cells);
        validateBoardInvariants(copy);
        this.cells = copy;
    }

    private static void validateBoardInvariants(List<BoardCell> cells) {
        Set<Integer> seenCardIds = new HashSet<>(TOTAL_CELLS);
        Set<String> seenAnswers = new HashSet<>(TOTAL_CELLS);

        for (int i = 0; i < TOTAL_CELLS; i++) {
            BoardCell cell = cells.get(i);
            if (cell.getCellIndex() != i) {
                throw new IllegalArgumentException(
                        "Cells must be ordered sequentially by cellIndex 0..15; expected "
                                + i + " but got " + cell.getCellIndex()
                );
            }
            if (!seenCardIds.add(cell.getCardId())) {
                throw new IllegalArgumentException(
                        "Board4x4 must not contain duplicate cardId: " + cell.getCardId()
                );
            }
            String normalizedAnswer = cell.getAnswer().trim().toLowerCase(Locale.ROOT);
            if (!seenAnswers.add(normalizedAnswer)) {
                throw new IllegalArgumentException(
                        "Board4x4 must not contain duplicate answer: '" + cell.getAnswer() + "'"
                );
            }
        }
    }

    public List<BoardCell> getCells() {
        return cells;
    }

    public BoardCell getCell(int cellIndex) {
        if (cellIndex < 0 || cellIndex >= TOTAL_CELLS) {
            throw new IndexOutOfBoundsException("cellIndex must be between 0 and 15, got: " + cellIndex);
        }
        return cells.get(cellIndex);
    }

    public BoardCell getCell(int row, int col) {
        if (row < 0 || row >= GRID_SIZE || col < 0 || col >= GRID_SIZE) {
            throw new IndexOutOfBoundsException(
                    "row and col must be between 0 and 3, got: (" + row + ", " + col + ")"
            );
        }
        return cells.get(row * GRID_SIZE + col);
    }

    public Optional<BoardCell> findByCardId(int cardId) {
        return cells.stream()
                .filter(cell -> cell.getCardId() == cardId)
                .findFirst();
    }

    public boolean containsCardId(int cardId) {
        return findByCardId(cardId).isPresent();
    }

    public int getMarkedCount() {
        return (int) cells.stream()
                .filter(BoardCell::isMarked)
                .count();
    }
}
