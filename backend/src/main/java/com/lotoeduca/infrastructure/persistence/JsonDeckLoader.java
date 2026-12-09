package com.lotoeduca.infrastructure.persistence;

import com.lotoeduca.domain.exception.InvalidDeckException;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;
import com.lotoeduca.domain.port.DeckProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public class JsonDeckLoader implements DeckProvider {

    private static final Logger log = LoggerFactory.getLogger(JsonDeckLoader.class);

    private final Map<String, Deck> decksById;

    @Autowired
    public JsonDeckLoader(
            ObjectMapper objectMapper,
            @Value("${lotoeduca.datasets-path:../datasets}") String datasetsPath
    ) {
        this(objectMapper, Path.of(Objects.requireNonNull(datasetsPath, "datasetsPath must not be null")));
    }

    public JsonDeckLoader(ObjectMapper objectMapper, Path datasetsDirectory) {
        Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        Objects.requireNonNull(datasetsDirectory, "datasetsDirectory must not be null");
        this.decksById = loadAllDecksFailFast(objectMapper, datasetsDirectory);
    }

    @Override
    public Optional<Deck> findById(String deckId) {
        if (deckId == null || deckId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(decksById.get(deckId.trim()));
    }

    @Override
    public List<Deck> findAll() {
        return List.copyOf(decksById.values());
    }

    @Override
    public boolean existsById(String deckId) {
        return findById(deckId).isPresent();
    }

    private Map<String, Deck> loadAllDecksFailFast(ObjectMapper objectMapper, Path datasetsDirectory) {
        if (!Files.exists(datasetsDirectory) || !Files.isDirectory(datasetsDirectory)) {
            throw new InvalidDeckException(
                    "Datasets directory does not exist or is not a directory: " + datasetsDirectory.toAbsolutePath()
            );
        }

        List<Path> jsonFiles = listDirectJsonFiles(datasetsDirectory);
        if (jsonFiles.isEmpty()) {
            throw new InvalidDeckException(
                    "No deck JSON files found in datasets directory: " + datasetsDirectory.toAbsolutePath()
            );
        }

        Map<String, Deck> loadedDecks = new LinkedHashMap<>();
        Map<String, String> deckIdToFileName = new LinkedHashMap<>();

        for (Path file : jsonFiles) {
            String fileName = file.getFileName().toString();
            Deck deck = parseAndValidateDeck(objectMapper, file, fileName);

            String existingFile = deckIdToFileName.putIfAbsent(deck.deckId(), fileName);
            if (existingFile != null) {
                throw new InvalidDeckException(
                        "Duplicate deckId '" + deck.deckId() + "' found in file '" + fileName
                                + "' (already defined in '" + existingFile + "')"
                );
            }
            loadedDecks.put(deck.deckId(), deck);
        }

        log.info("Loaded {} valid educational deck(s) from {}: {}",
                loadedDecks.size(), datasetsDirectory.toAbsolutePath(), loadedDecks.keySet());

        return Collections.unmodifiableMap(loadedDecks);
    }

    private List<Path> listDirectJsonFiles(Path datasetsDirectory) {
        try (Stream<Path> entries = Files.list(datasetsDirectory)) {
            return entries
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
        } catch (IOException ex) {
            throw new InvalidDeckException(
                    "Failed to scan datasets directory: " + datasetsDirectory.toAbsolutePath(),
                    ex
            );
        }
    }

    private Deck parseAndValidateDeck(ObjectMapper objectMapper, Path file, String fileName) {
        RawDeckJson raw;
        try {
            raw = objectMapper.readValue(file.toFile(), RawDeckJson.class);
        } catch (JacksonException ex) {
            throw new InvalidDeckException(
                    "File '" + fileName + "': invalid JSON syntax or structure - " + ex.getOriginalMessage(),
                    ex
            );
        } catch (RuntimeException ex) {
            throw new InvalidDeckException(
                    "File '" + fileName + "': failed to read deck JSON - " + ex.getMessage(),
                    ex
            );
        }

        if (raw == null) {
            throw new InvalidDeckException("File '" + fileName + "': deck JSON must not be empty");
        }

        String deckId = requireNonBlank(raw.deckId(), fileName, "deckId");
        String title = requireNonBlank(raw.title(), fileName, "title");
        String category = requireNonBlank(raw.category(), fileName, "category");
        String language = requireNonBlank(raw.language(), fileName, "language");

        if (raw.cards() == null) {
            throw new InvalidDeckException("File '" + fileName + "': required field 'cards' is missing or null");
        }
        if (raw.cards().size() != Deck.EXPECTED_CARD_COUNT) {
            throw new InvalidDeckException(
                    "File '" + fileName + "': expected exactly " + Deck.EXPECTED_CARD_COUNT
                            + " cards, but found " + raw.cards().size()
            );
        }

        List<Card> cards = new ArrayList<>(Deck.EXPECTED_CARD_COUNT);
        Set<Integer> seenIds = new HashSet<>(Deck.EXPECTED_CARD_COUNT);
        Set<String> seenQuestions = new HashSet<>(Deck.EXPECTED_CARD_COUNT);
        Set<String> seenAnswers = new HashSet<>(Deck.EXPECTED_CARD_COUNT);

        for (int index = 0; index < raw.cards().size(); index++) {
            RawCardJson rawCard = raw.cards().get(index);
            if (rawCard == null) {
                throw new InvalidDeckException(
                        "File '" + fileName + "': card at index " + index + " is null"
                );
            }

            Integer cardId = rawCard.id();
            if (cardId == null || cardId < 1 || cardId > Deck.EXPECTED_CARD_COUNT) {
                throw new InvalidDeckException(
                        "File '" + fileName + "': card at index " + index
                                + " has invalid id " + cardId + " (must be between 1 and " + Deck.EXPECTED_CARD_COUNT + ")"
                );
            }
            if (!seenIds.add(cardId)) {
                throw new InvalidDeckException(
                        "File '" + fileName + "': duplicate card id " + cardId
                );
            }

            String question = requireNonBlank(rawCard.question(), fileName, "cards[" + index + "].question");
            String answer = requireNonBlank(rawCard.answer(), fileName, "cards[" + index + "].answer");

            String normalizedQuestion = question.trim().toLowerCase(Locale.ROOT);
            if (!seenQuestions.add(normalizedQuestion)) {
                throw new InvalidDeckException(
                        "File '" + fileName + "': duplicate question '" + question + "' (card id " + cardId + ")"
                );
            }

            String normalizedAnswer = answer.trim().toLowerCase(Locale.ROOT);
            if (!seenAnswers.add(normalizedAnswer)) {
                throw new InvalidDeckException(
                        "File '" + fileName + "': duplicate answer '" + answer + "' (card id " + cardId + ")"
                );
            }

            cards.add(new Card(cardId, question, answer));
        }

        return new Deck(deckId, title, category, language, cards);
    }

    private static String requireNonBlank(String value, String fileName, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidDeckException(
                    "File '" + fileName + "': required field '" + fieldName + "' is null or blank"
            );
        }
        return value.trim();
    }

    private record RawDeckJson(
            String deckId,
            String title,
            String category,
            String language,
            List<RawCardJson> cards
    ) {
    }

    private record RawCardJson(
            Integer id,
            String question,
            String answer
    ) {
    }
}
