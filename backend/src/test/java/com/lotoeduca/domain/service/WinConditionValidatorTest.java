package com.lotoeduca.domain.service;

import com.lotoeduca.domain.model.Board4x4;
import com.lotoeduca.domain.model.BoardCell;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WinConditionValidatorTest {

    private final WinConditionValidator validator = new WinConditionValidator();

    private static Board4x4 freshBoard() {
        List<BoardCell> cells = IntStream.range(0, 16)
                .mapToObj(i -> new BoardCell(i, i + 1, "Answer " + (i + 1)))
                .toList();
        return new Board4x4(cells);
    }

    static Stream<List<Integer>> allTenWinningLines() {
        return Stream.of(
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
    }

    @ParameterizedTest
    @MethodSource("allTenWinningLines")
    void shouldDetectEveryWinningLineOfTheTenCombinations(List<Integer> expectedLine) {
        Board4x4 board = freshBoard();
        for (int index : expectedLine) {
            board.getCell(index).mark();
        }

        Optional<List<Integer>> result = validator.findWinningLine(board);

        assertTrue(result.isPresent(), "Expected winning line for " + expectedLine);
        assertEquals(expectedLine, result.get());
    }

    @Test
    void shouldReturnEmptyForFourCornersFalsePositive() {
        Board4x4 board = freshBoard();
        List.of(0, 3, 12, 15).forEach(i -> board.getCell(i).mark());

        assertTrue(validator.findWinningLine(board).isEmpty());
    }

    @Test
    void shouldReturnEmptyForLShapeFalsePositive() {
        Board4x4 board = freshBoard();
        List.of(0, 4, 8, 9).forEach(i -> board.getCell(i).mark());

        assertTrue(validator.findWinningLine(board).isEmpty());
    }

    @Test
    void shouldReturnEmptyForScatteredCellsAndIncompleteLine() {
        Board4x4 scatteredBoard = freshBoard();
        List.of(0, 6, 11, 13).forEach(i -> scatteredBoard.getCell(i).mark());
        assertTrue(validator.findWinningLine(scatteredBoard).isEmpty());

        Board4x4 threeInARowBoard = freshBoard();
        List.of(0, 1, 2).forEach(i -> threeInARowBoard.getCell(i).mark());
        assertTrue(validator.findWinningLine(threeInARowBoard).isEmpty());
    }
}
