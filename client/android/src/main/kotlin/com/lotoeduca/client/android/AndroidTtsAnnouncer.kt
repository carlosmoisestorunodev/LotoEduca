package com.lotoeduca.client.android

import android.content.Context
import android.speech.tts.TextToSpeech
import com.lotoeduca.client.audio.CardAnnouncer
import com.lotoeduca.client.audio.CardSpeechFormatter
import java.util.Locale

class AndroidTtsAnnouncer(context: Context) : CardAnnouncer {

    @Volatile
    override var isVoiceMuted: Boolean = false

    @Volatile
    private var isInitialized: Boolean = false

    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            isInitialized = (status == TextToSpeech.SUCCESS)
            if (isInitialized) {
                tts?.language = Locale("es", "ES")
            }
        }
    }

    override fun announceCard(question: String, deckId: String) {
        if (isVoiceMuted || !isInitialized) return
        val engine = tts ?: return

        val spokenText = CardSpeechFormatter.formatForSpeech(question, deckId)
        if (spokenText.isEmpty()) return

        val locale = if (CardSpeechFormatter.languageTagForDeck(deckId) == CardSpeechFormatter.LANG_EN) {
            Locale.US
        } else {
            Locale("es", "ES")
        }
        engine.language = locale
        engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "card_utterance")
    }

    override fun stop() {
        runCatching { tts?.stop() }
    }

    override fun dispose() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isInitialized = false
    }
}
