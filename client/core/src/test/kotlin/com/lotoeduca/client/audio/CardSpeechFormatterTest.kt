package com.lotoeduca.client.audio

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CardSpeechFormatterTest {

    @Test
    fun `should convert multiplication symbols into spoken Spanish por for math deck`() {
        assertEquals("7 por 5", CardSpeechFormatter.formatForSpeech("7 × 5", "math-multiplication"))
        assertEquals("7 por 5", CardSpeechFormatter.formatForSpeech("7 x 5", "math-multiplication"))
        assertEquals("12 por 11", CardSpeechFormatter.formatForSpeech(" 12 X 11 ", "math-multiplication"))
    }

    @Test
    fun `should preserve question text unchanged for non-math decks`() {
        assertEquals("Au", CardSpeechFormatter.formatForSpeech("Au", "chemistry-elements"))
        assertEquals("To go (Past)", CardSpeechFormatter.formatForSpeech("To go (Past)", "english-verbs"))
    }

    @Test
    fun `should select en-US for english-verbs and es-ES for other decks`() {
        assertEquals("en-US", CardSpeechFormatter.languageTagForDeck("english-verbs"))
        assertEquals("es-ES", CardSpeechFormatter.languageTagForDeck("math-multiplication"))
        assertEquals("es-ES", CardSpeechFormatter.languageTagForDeck("chemistry-elements"))
        assertEquals("es-ES", CardSpeechFormatter.languageTagForDeck("custom-deck"))
    }

    @Test
    fun `should toggle mute safely on NoOpCardAnnouncer and AudioManager without Gdx audio`() {
        val announcer = NoOpCardAnnouncer()
        assertFalse(announcer.isVoiceMuted)
        assertTrue(announcer.toggleVoiceMute())
        assertFalse(announcer.toggleVoiceMute())

        val audioManager = AudioManager()
        assertFalse(audioManager.isSfxMuted)
        assertTrue(audioManager.toggleSfxMute())
        audioManager.playClick()
        audioManager.playCardCalled()
        audioManager.playMarkSuccess()
        audioManager.playMarkError()
        audioManager.playWin()
        audioManager.dispose()
    }
}
