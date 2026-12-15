package com.lotoeduca.client

import com.lotoeduca.client.ui.state.HomeInputValidator
import com.lotoeduca.client.ui.state.ValidationResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HomeInputValidatorTest {

    @Test
    fun `should accept valid trimmed player names between 2 and 15 characters`() {
        val result = HomeInputValidator.validatePlayerName("  Carlos  ")
        assertTrue(result is ValidationResult.Valid)
        assertEquals("Carlos", (result as ValidationResult.Valid).value)

        assertTrue(HomeInputValidator.validatePlayerName("Al") is ValidationResult.Valid)
        assertTrue(HomeInputValidator.validatePlayerName("123456789012345") is ValidationResult.Valid)
    }

    @Test
    fun `should reject blank, too short, or too long player names`() {
        assertTrue(HomeInputValidator.validatePlayerName(null) is ValidationResult.Invalid)
        assertTrue(HomeInputValidator.validatePlayerName("") is ValidationResult.Invalid)
        assertTrue(HomeInputValidator.validatePlayerName("   ") is ValidationResult.Invalid)
        assertTrue(HomeInputValidator.validatePlayerName("A") is ValidationResult.Invalid)
        assertTrue(HomeInputValidator.validatePlayerName("NombreDemasiadoLargo16") is ValidationResult.Invalid)
    }

    @Test
    fun `should trim and uppercase valid 6-character alphanumeric room codes`() {
        val result = HomeInputValidator.validateAndNormalizeRoomCode(" a7x9k2 ")
        assertTrue(result is ValidationResult.Valid)
        assertEquals("A7X9K2", (result as ValidationResult.Valid).value)
    }

    @Test
    fun `should reject room codes with invalid length or non-alphanumeric symbols`() {
        assertTrue(HomeInputValidator.validateAndNormalizeRoomCode(null) is ValidationResult.Invalid)
        assertTrue(HomeInputValidator.validateAndNormalizeRoomCode("") is ValidationResult.Invalid)
        assertTrue(HomeInputValidator.validateAndNormalizeRoomCode("A7X9K") is ValidationResult.Invalid)
        assertTrue(HomeInputValidator.validateAndNormalizeRoomCode("A7X9K2Z") is ValidationResult.Invalid)
        assertTrue(HomeInputValidator.validateAndNormalizeRoomCode("A7X-K2") is ValidationResult.Invalid)
        assertTrue(HomeInputValidator.validateAndNormalizeRoomCode("A7X 92") is ValidationResult.Invalid)
    }
}
