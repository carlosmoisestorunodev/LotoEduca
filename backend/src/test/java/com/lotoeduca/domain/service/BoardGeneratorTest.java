package com.lotoeduca.domain.service;

import com.lotoeduca.domain.model.Board4x4;
import com.lotoeduca.domain.model.BoardCell;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardGeneratorTest {

    private static Deck sampleDeck() {
        List<Card> cards = IntStream.rangeClosed(1, Deck.EXPECTED_CARD_COUNT)
                .mapToObj(i -> new Card(i, "Question " + i, "Answer " + i))
                .toList();
        return new Deck("sample-deck", "Sample Deck", "CUSTOM", "es", cards);
    }

    @Test
    void shouldGenerateBoardWithSixteenSequentialCellsUnmarkedByDefault() {
        Deck deck = sampleDeck();
        BoardGenerator generator = new BoardGenerator(new Random(42L));

        Board4x4 board = generator.generate(deck);

        assertEquals(16, board.getCells().size());
        for (int expectedIndex = 0; expectedIndex < 16; expectedIndex++) {
            BoardCell cell = board.getCell(expectedIndex);
            assertEquals(expectedIndex, cell.getCellIndex());
            assertFalse(cell.isMarked());
        }
        assertEquals(0, board.getMarkedCount());
    }

    @Test
    void shouldIncludeOnlyCardsPresentInOriginalDeckWithNoDuplicates() {
        Deck deck = sampleDeck();
        Map<Integer, Card> deckCardsById = deck.cards().stream()
                .collect(Collectors.toMap(Card::id, Function.identity()));

        BoardGenerator generator = new BoardGenerator(new Random(12345L));
        Board4x4 board = generator.generate(deck);

        Set<Integer> cardIds = new HashSet<>();
        Set<String> normalizedAnswers = new HashSet<>();

        for (BoardCell cell : board.getCells()) {
            Card original = deckCardsById.get(cell.getCardId());
            assertTrue(original != null, "Card id " + cell.getCardId() + " must exist in deck");
            assertEquals(original.answer(), cell.getAnswer());
            assertTrue(cardIds.add(cell.getCardId()), "Duplicate cardId: " + cell.getCardId());
            assertTrue(
                    normalizedAnswers.add(cell.getAnswer().trim().toLowerCase(Locale.ROOT)),
                    "Duplicate answer: " + cell.getAnswer()
            );
        }

        assertEquals(16, cardIds.size());
        assertEquals(16, normalizedAnswers.size());
    }

    @Test
    void shouldGenerateFourValidAndIndependentBoardsForFourPlayers() {
        Deck deck = sampleDeck();
        BoardGenerator generator = new BoardGenerator(new Random(999L));

        List<Board4x4> playerBoards = IntStream.range(0, 4)
                .mapToObj(i -> generator.generate(deck))
                .toList();

        Set<List<Integer>> distinctBoardLayouts = new HashSet<>();
        for (Board4x4 board : playerBoards) {
            assertEquals(16, board.getCells().size());
            List<Integer> layout = board.getCells().stream()
                    .map(BoardCell::getCardId)
                    .toList();
            assertEquals(16, new HashSet<>(layout).size());
            distinctBoardLayouts.add(layout);
        }

        // All 4 boards should have distinct layouts
        assertEquals(4, distinctBoardLayouts.size());

        // Mutating cell state in player 1's board must not affect any other player's board
        playerBoards.get(0).getCell(0).mark();
        assertEquals(1, playerBoards.get(0).getMarkedCount());
        for (int i = 1; i < 4; i++) {
            assertEquals(0, playerBoards.get(i).getMarkedCount());
            assertFalse(playerBoards.get(i).getCell(0).isMarked());
        }
    }

    @Test
    void shouldProduceDeterministicBoardsForSameSeedAndDifferentForDifferentSeeds() {
        Deck deck = sampleDeck();

        Board4x4 boardA = new BoardGenerator(new Random(7L)).generate(deck);
        Board4x4 boardB = new BoardGenerator(new Random(7L)).generate(deck);
        Board4x4 boardC = new BoardGenerator(new Random(8L)).generate(deck);

        assertEquals(boardA.getCells(), boardB.getCells());
        assertNotEquals(boardA.getCells(), boardC.getCells());
    }
}
