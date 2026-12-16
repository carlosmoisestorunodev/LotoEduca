package com.lotoeduca.client.audio

interface CardAnnouncer {
    var isVoiceMuted: Boolean

    fun toggleVoiceMute(): Boolean {
        isVoiceMuted = !isVoiceMuted
        if (isVoiceMuted) {
            stop()
        }
        return isVoiceMuted
    }

    fun announceCard(question: String, deckId: String)

    fun stop()

    fun dispose()
}
