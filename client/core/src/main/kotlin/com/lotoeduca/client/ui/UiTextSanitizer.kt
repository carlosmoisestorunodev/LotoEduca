package com.lotoeduca.client.ui

import java.text.Normalizer

object UiTextSanitizer {

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    /**
     * Sanitizes text for libGDX's default ASCII BitmapFont so missing glyphs (such as '×' or
     * accented characters) never render as empty square boxes ('□').
     * When [supportsExtendedGlyphs] is true (e.g. a FreeType TTF font is loaded), returns [text] as-is.
     */
    fun sanitize(text: String, supportsExtendedGlyphs: Boolean = false): String {
        if (supportsExtendedGlyphs || text.isEmpty()) {
            return text
        }

        val replaced = text
            .replace("×", "x")
            .replace("÷", "/")
            .replace("—", "-")
            .replace("–", "-")
            .replace("¿", "")
            .replace("¡", "")

        val normalized = Normalizer.normalize(replaced, Normalizer.Form.NFD)
        val asciiOnly = DIACRITICS_REGEX.replace(normalized, "")
        return buildString(asciiOnly.length) {
            for (ch in asciiOnly) {
                if (ch.code in 0x20..0x7E || ch == '\n' || ch == '\r' || ch == '\t') {
                    append(ch)
                }
            }
        }
    }
}
