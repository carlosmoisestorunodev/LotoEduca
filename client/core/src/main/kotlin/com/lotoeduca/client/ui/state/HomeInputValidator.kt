package com.lotoeduca.client.ui.state

import java.util.Locale

sealed class ValidationResult {
    data class Valid(val value: String) : ValidationResult()
    data class Invalid(val message: String) : ValidationResult()
}

object HomeInputValidator {

    const val MIN_NAME_LENGTH = 2
    const val MAX_NAME_LENGTH = 15
    const val ROOM_CODE_LENGTH = 6

    private val ROOM_CODE_REGEX = Regex("^[A-Z0-9]{6}$")

    fun validatePlayerName(rawName: String?): ValidationResult {
        val trimmed = rawName?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Ingresa tu nombre para continuar.")
        }
        if (trimmed.length < MIN_NAME_LENGTH) {
            return ValidationResult.Invalid("El nombre debe tener al menos $MIN_NAME_LENGTH caracteres.")
        }
        if (trimmed.length > MAX_NAME_LENGTH) {
            return ValidationResult.Invalid("El nombre no puede superar $MAX_NAME_LENGTH caracteres.")
        }
        return ValidationResult.Valid(trimmed)
    }

    fun validateAndNormalizeRoomCode(rawCode: String?): ValidationResult {
        val normalized = rawCode?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (normalized.length != ROOM_CODE_LENGTH) {
            return ValidationResult.Invalid("El código de sala debe tener exactamente $ROOM_CODE_LENGTH caracteres.")
        }
        if (!ROOM_CODE_REGEX.matches(normalized)) {
            return ValidationResult.Invalid("El código de sala solo puede contener letras y números.")
        }
        return ValidationResult.Valid(normalized)
    }
}
