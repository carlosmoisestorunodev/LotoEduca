package com.lotoeduca.domain;

import com.lotoeduca.domain.model.RoomCodeGenerator;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomCodeGeneratorTest {

    private final RoomCodeGenerator generator = new RoomCodeGenerator();

    @Test
    void shouldGenerateSixCharacterUppercaseAlphanumericCodesWithoutAmbiguousCharacters() {
        Set<String> generated = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            String code = generator.generate();
            assertEquals(6, code.length());
            assertTrue(RoomCodeGenerator.isValid(code), "Invalid code: " + code);
            assertFalse(code.contains("O"), "Code must not contain O: " + code);
            assertFalse(code.contains("0"), "Code must not contain 0: " + code);
            assertFalse(code.contains("I"), "Code must not contain I: " + code);
            assertFalse(code.contains("1"), "Code must not contain 1: " + code);
            generated.add(code);
        }
        assertTrue(generated.size() > 195, "Expected high uniqueness across generated codes");
    }

    @Test
    void shouldRejectInvalidRoomCodes() {
        assertFalse(RoomCodeGenerator.isValid(null));
        assertFalse(RoomCodeGenerator.isValid("ABC12"));
        assertFalse(RoomCodeGenerator.isValid("ABCDEFG"));
        assertFalse(RoomCodeGenerator.isValid("ABCD0E"));
        assertFalse(RoomCodeGenerator.isValid("ABCDOE"));
        assertFalse(RoomCodeGenerator.isValid("ABCD1E"));
        assertFalse(RoomCodeGenerator.isValid("ABCDIE"));
        assertFalse(RoomCodeGenerator.isValid("abcdef"));
    }
}
