package com.lotoeduca.domain.model;

import java.util.Objects;

public class BoardCell {

    private final int cellIndex;
    private final int cardId;
    private final String answer;
    private boolean marked;

    public BoardCell(int cellIndex, int cardId, String answer) {
        if (cellIndex < 0 || cellIndex >= Board4x4.TOTAL_CELLS) {
            throw new IllegalArgumentException(
                    "cellIndex must be between 0 and " + (Board4x4.TOTAL_CELLS - 1) + ", got: " + cellIndex
            );
        }
        if (cardId < 1 || cardId > Deck.EXPECTED_CARD_COUNT) {
            throw new IllegalArgumentException(
                    "cardId must be between 1 and " + Deck.EXPECTED_CARD_COUNT + ", got: " + cardId
            );
        }
        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException("answer must not be null or blank");
        }
        this.cellIndex = cellIndex;
        this.cardId = cardId;
        this.answer = answer;
        this.marked = false;
    }

    public int getCellIndex() {
        return cellIndex;
    }

    public int getCardId() {
        return cardId;
    }

    public String getAnswer() {
        return answer;
    }

    public boolean isMarked() {
        return marked;
    }

    public void mark() {
        this.marked = true;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BoardCell boardCell)) return false;
        return cellIndex == boardCell.cellIndex
                && cardId == boardCell.cardId
                && marked == boardCell.marked
                && Objects.equals(answer, boardCell.answer);
    }

    @Override
    public int hashCode() {
        return Objects.hash(cellIndex, cardId, answer, marked);
    }

    @Override
    public String toString() {
        return "BoardCell{cellIndex=" + cellIndex
                + ", cardId=" + cardId
                + ", answer='" + answer + '\''
                + ", marked=" + marked + '}';
    }
}
