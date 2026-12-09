package com.lotoeduca.application.dto;

import com.lotoeduca.domain.model.Board4x4;

import java.util.List;

public record BoardAssignedPayload(
        String roomCode,
        List<BoardCellDto> cells
) {
    public BoardAssignedPayload {
        cells = cells == null ? List.of() : List.copyOf(cells);
    }

    public static BoardAssignedPayload from(String roomCode, Board4x4 board) {
        return new BoardAssignedPayload(
                roomCode,
                board.getCells().stream()
                        .map(BoardCellDto::from)
                        .toList()
        );
    }
}
