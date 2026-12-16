package com.lotoeduca.client.audio

class NoOpCardAnnouncer : CardAnnouncer {
    override var isVoiceMuted: Boolean = false

    override fun announceCard(question: String, deckId: String) = Unit

    override fun stop() = Unit

    override fun dispose() = Unit
}
