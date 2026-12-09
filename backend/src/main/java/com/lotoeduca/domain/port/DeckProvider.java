package com.lotoeduca.domain.port;

import com.lotoeduca.domain.model.Deck;

import java.util.List;
import java.util.Optional;

public interface DeckProvider {

    Optional<Deck> findById(String deckId);

    List<Deck> findAll();

    boolean existsById(String deckId);
}
