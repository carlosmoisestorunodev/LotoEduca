package com.lotoeduca.infrastructure.persistence;

import com.lotoeduca.domain.exception.InvalidDeckException;
import com.lotoeduca.domain.model.Deck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonDeckLoaderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldLoadAllThreeRealDatasetsSuccessfully() {
        Path realDatasetsDir = Path.of("..", "datasets");
        JsonDeckLoader loader = new JsonDeckLoader(objectMapper, realDatasetsDir);

        assertEquals(3, loader.findAll().size());
        assertTrue(loader.existsById("math-multiplication"));
        assertTrue(loader.existsById("chemistry-elements"));
        assertTrue(loader.existsById("english-verbs"));
        assertFalse(loader.existsById("non-existent-deck"));

        Deck mathDeck = loader.findById("math-multiplication").orElseThrow();
        assertEquals("MATHEMATICS", mathDeck.category());
        assertEquals("es", mathDeck.language());
        assertEquals(54, mathDeck.cards().size());

        Deck chemDeck = loader.findById("chemistry-elements").orElseThrow();
        assertEquals("CHEMISTRY", chemDeck.category());
        assertEquals("es", chemDeck.language());
        assertEquals(54, chemDeck.cards().size());

        Deck englishDeck = loader.findById("english-verbs").orElseThrow();
        assertEquals("ENGLISH", englishDeck.category());
        assertEquals("en", englishDeck.language());
        assertEquals(54, englishDeck.cards().size());
    }

    @ParameterizedTest
    @ValueSource(ints = {53, 55})
    void shouldFailFastWhenDeckDoesNotHaveExactly54Cards(int cardCount, @TempDir Path tempDir) throws IOException {
        Map<String, Object> deckJson = buildDeckMap("bad-count", cardCount);
        writeJson(tempDir.resolve("bad-count.json"), deckJson);

        InvalidDeckException ex = assertThrows(
                InvalidDeckException.class,
                () -> new JsonDeckLoader(objectMapper, tempDir)
        );

        assertTrue(ex.getMessage().contains("bad-count.json"));
        assertTrue(ex.getMessage().contains("54"));
    }

    @Test
    void shouldFailFastWhenAnswersDuplicateIgnoringCaseAndWhitespace(@TempDir Path tempDir) throws IOException {
        Map<String, Object> deckJson = buildDeckMap("dup-answer", 54);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cards = (List<Map<String, Object>>) deckJson.get("cards");
        cards.get(0).put("answer", "Oro");
        cards.get(1).put("answer", " oro ");

        writeJson(tempDir.resolve("dup-answer.json"), deckJson);

        InvalidDeckException ex = assertThrows(
                InvalidDeckException.class,
                () -> new JsonDeckLoader(objectMapper, tempDir)
        );

        assertTrue(ex.getMessage().contains("dup-answer.json"));
        assertTrue(ex.getMessage().toLowerCase().contains("duplicate answer"));
    }

    @Test
    void shouldFailFastWhenQuestionsAreDuplicated(@TempDir Path tempDir) throws IOException {
        Map<String, Object> deckJson = buildDeckMap("dup-question", 54);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cards = (List<Map<String, Object>>) deckJson.get("cards");
        cards.get(0).put("question", "Au");
        cards.get(1).put("question", "  au ");

        writeJson(tempDir.resolve("dup-question.json"), deckJson);

        InvalidDeckException ex = assertThrows(
                InvalidDeckException.class,
                () -> new JsonDeckLoader(objectMapper, tempDir)
        );

        assertTrue(ex.getMessage().contains("dup-question.json"));
        assertTrue(ex.getMessage().toLowerCase().contains("duplicate question"));
    }

    @Test
    void shouldFailFastWhenCardIdsAreDuplicated(@TempDir Path tempDir) throws IOException {
        Map<String, Object> deckJson = buildDeckMap("dup-id", 54);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cards = (List<Map<String, Object>>) deckJson.get("cards");
        cards.get(1).put("id", 1);

        writeJson(tempDir.resolve("dup-id.json"), deckJson);

        InvalidDeckException ex = assertThrows(
                InvalidDeckException.class,
                () -> new JsonDeckLoader(objectMapper, tempDir)
        );

        assertTrue(ex.getMessage().contains("dup-id.json"));
        assertTrue(ex.getMessage().toLowerCase().contains("duplicate card id"));
    }

    @Test
    void shouldFailFastWhenDuplicateDeckIdAcrossTwoFiles(@TempDir Path tempDir) throws IOException {
        writeJson(tempDir.resolve("deck-a.json"), buildDeckMap("same-deck-id", 54));
        writeJson(tempDir.resolve("deck-b.json"), buildDeckMap("same-deck-id", 54));

        InvalidDeckException ex = assertThrows(
                InvalidDeckException.class,
                () -> new JsonDeckLoader(objectMapper, tempDir)
        );

        assertTrue(ex.getMessage().contains("same-deck-id"));
        assertTrue(ex.getMessage().contains("deck-b.json"));
    }

    @Test
    void shouldFailFastWhenRequiredRootFieldIsMissing(@TempDir Path tempDir) throws IOException {
        Map<String, Object> deckJson = buildDeckMap("missing-title", 54);
        deckJson.put("title", "   ");
        writeJson(tempDir.resolve("missing-title.json"), deckJson);

        InvalidDeckException ex = assertThrows(
                InvalidDeckException.class,
                () -> new JsonDeckLoader(objectMapper, tempDir)
        );

        assertTrue(ex.getMessage().contains("missing-title.json"));
        assertTrue(ex.getMessage().contains("title"));
    }

    @Test
    void shouldIgnoreFilesInsideSchemaSubdirectory(@TempDir Path tempDir) throws IOException {
        writeJson(tempDir.resolve("valid-deck.json"), buildDeckMap("valid-deck", 54));

        Path schemaDir = tempDir.resolve("schema");
        Files.createDirectories(schemaDir);
        Files.writeString(
                schemaDir.resolve("deck.schema.json"),
                "{ \"not\": \"a valid deck\" }",
                StandardCharsets.UTF_8
        );

        JsonDeckLoader loader = new JsonDeckLoader(objectMapper, tempDir);

        assertEquals(1, loader.findAll().size());
        assertTrue(loader.existsById("valid-deck"));
    }

    private Map<String, Object> buildDeckMap(String deckId, int cardCount) {
        List<Map<String, Object>> cards = new ArrayList<>(cardCount);
        for (int i = 1; i <= cardCount; i++) {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("id", i);
            card.put("question", "Question " + i);
            card.put("answer", "Answer " + i);
            cards.add(card);
        }

        Map<String, Object> deck = new LinkedHashMap<>();
        deck.put("deckId", deckId);
        deck.put("title", "Deck " + deckId);
        deck.put("category", "CUSTOM");
        deck.put("language", "es");
        deck.put("cards", cards);
        return deck;
    }

    private void writeJson(Path path, Object payload) throws IOException {
        String json = objectMapper.writeValueAsString(payload);
        Files.writeString(path, json, StandardCharsets.UTF_8);
    }
}
