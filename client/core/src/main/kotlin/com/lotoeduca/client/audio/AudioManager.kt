package com.lotoeduca.client.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable

class AudioManager : Disposable {

    var isSfxMuted: Boolean = false

    private val clickSound: Sound? = loadSound("sounds/click.wav")
    private val cardCalledSound: Sound? = loadSound("sounds/card_called.wav")
    private val markOkSound: Sound? = loadSound("sounds/mark_ok.wav")
    private val markErrorSound: Sound? = loadSound("sounds/mark_error.wav")
    private val winSound: Sound? = loadSound("sounds/win.wav")

    fun toggleSfxMute(): Boolean {
        isSfxMuted = !isSfxMuted
        return isSfxMuted
    }

    fun playClick() = play(clickSound, 0.55f)

    fun playCardCalled() = play(cardCalledSound, 0.65f)

    fun playMarkSuccess() = play(markOkSound, 0.75f)

    fun playMarkError() = play(markErrorSound, 0.70f)

    fun playWin() = play(winSound, 0.85f)

    private fun play(sound: Sound?, volume: Float) {
        if (isSfxMuted || sound == null) return
        runCatching { sound.play(volume) }
    }

    private fun loadSound(path: String): Sound? {
        val audio = Gdx.audio ?: return null
        val files = Gdx.files ?: return null
        return runCatching {
            val handle = files.internal(path)
            if (handle.exists()) audio.newSound(handle) else null
        }.getOrNull()
    }

    override fun dispose() {
        listOf(clickSound, cardCalledSound, markOkSound, markErrorSound, winSound).forEach { sound ->
            runCatching { sound?.dispose() }
        }
    }
}
