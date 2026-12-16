package com.lotoeduca.client

import com.lotoeduca.client.ui.UiTextSanitizer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UiTextSanitizerTest {

    @Test
    fun `should replace multiplication sign and accents when using default ASCII BitmapFont`() {
        assertEquals("7 x 8", UiTextSanitizer.sanitize("7 × 8"))
        assertEquals("12 / 4", UiTextSanitizer.sanitize("12 ÷ 4"))
        assertEquals("Estano", UiTextSanitizer.sanitize("Estaño"))
        assertEquals("Hidrogeno", UiTextSanitizer.sanitize("Hidrógeno"))
        assertEquals("Oxigeno", UiTextSanitizer.sanitize("Oxígeno"))
        assertEquals("Mazo agotado - Empate", UiTextSanitizer.sanitize("Mazo agotado — Empate"))
        assertEquals("Loteria! Gano Sofia", UiTextSanitizer.sanitize("¡Lotería! Ganó Sofía"))
    }

    @Test
    fun `should preserve extended glyphs unchanged when FreeType TTF font is active`() {
        assertEquals("7 × 8", UiTextSanitizer.sanitize("7 × 8", supportsExtendedGlyphs = true))
        assertEquals("Estaño", UiTextSanitizer.sanitize("Estaño", supportsExtendedGlyphs = true))
        assertEquals("¡Lotería! Ganó Sofía", UiTextSanitizer.sanitize("¡Lotería! Ganó Sofía", supportsExtendedGlyphs = true))
    }
}
