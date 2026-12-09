package com.lotoeduca.domain.service;

import com.lotoeduca.domain.model.Board4x4;
import com.lotoeduca.domain.model.BoardCell;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

public class BoardGenerator {

    private final RandomGenerator randomGenerator;

    public BoardGenerator() {
        this(new SecureRandom());
    }

    public BoardGenerator(RandomGenerator randomGenerator) {
        this.randomGenerator = Objects.requireNonNull(randomGenerator, "randomGenerator must not be null");
    }

    public Board4x4 generate(Deck deck) {
        Objects.requireNonNull(deck, "deck must not be null");

        List<Card> shuffledCards = new ArrayList<>(deck.cards());
        Collections.shuffle(shuffledCards, randomGenerator);

        List<BoardCell> cells = new ArrayList<>(Board4x4.TOTAL_CELLS);
        for (int index = 0; index < Board4x4.TOTAL_CELLS; index++) {
            Card card = shuffledCards.get(index);
            cells.add(new BoardCell(index, card.id(), card.answer()));
        }

        return new Board4x4(cells);
    }
}
