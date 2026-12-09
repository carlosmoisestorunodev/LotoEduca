package com.lotoeduca.application.dto;

import com.lotoeduca.domain.model.BoardCell;

public record BoardCellDto(
        int cellIndex,
        int cardId,
        String answer
) {
    public static BoardCellDto from(BoardCell cell) {
        return new BoardCellDto(
                cell.getCellIndex(),
                cell.getCardId(),
                cell.getAnswer()
        );
    }
}
