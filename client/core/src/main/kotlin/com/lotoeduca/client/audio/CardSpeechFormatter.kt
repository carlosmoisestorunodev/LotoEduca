package com.lotoeduca.client.audio

object CardSpeechFormatter {

    const val DECK_MATH_MULTIPLICATION = "math-multiplication"
    const val DECK_ENGLISH_VERBS = "english-verbs"

    const val LANG_ES = "es-ES"
    const val LANG_EN = "en-US"

    private val MULTIPLICATION_OP_REGEX = Regex("\\s*[×xX]\\s*")

    fun formatForSpeech(question: String, deckId: String): String {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return ""
        return if (deckId == DECK_MATH_MULTIPLICATION) {
            MULTIPLICATION_OP_REGEX.replace(trimmed, " por ")
        } else {
            trimmed
        }
    }

    fun languageTagForDeck(deckId: String): String =
        if (deckId == DECK_ENGLISH_VERBS) LANG_EN else LANG_ES
}
