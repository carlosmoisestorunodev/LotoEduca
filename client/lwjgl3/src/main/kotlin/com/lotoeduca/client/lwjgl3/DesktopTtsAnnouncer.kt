package com.lotoeduca.client.lwjgl3

import com.lotoeduca.client.audio.CardAnnouncer
import com.lotoeduca.client.audio.CardSpeechFormatter
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class DesktopTtsAnnouncer : CardAnnouncer {

    @Volatile
    override var isVoiceMuted: Boolean = false

    @Volatile
    private var activeProcess: Process? = null

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "lotoeduca-desktop-tts").apply { isDaemon = true }
    }

    override fun announceCard(question: String, deckId: String) {
        if (isVoiceMuted) return
        val spokenText = CardSpeechFormatter.formatForSpeech(question, deckId)
        if (spokenText.isEmpty()) return

        val sanitized = sanitizeForShell(spokenText)
        if (sanitized.isEmpty()) return

        val langTag = CardSpeechFormatter.languageTagForDeck(deckId)

        stop()
        executor.execute {
            if (isVoiceMuted) return@execute
            runCatching {
                val command = buildOsCommand(sanitized, langTag)
                val process = ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start()
                activeProcess = process
                process.waitFor()
            }
        }
    }

    override fun stop() {
        val process = activeProcess
        activeProcess = null
        runCatching { process?.destroyForcibly() }
    }

    override fun dispose() {
        stop()
        executor.shutdownNow()
    }

    private fun buildOsCommand(safeText: String, langTag: String): List<String> {
        val osName = System.getProperty("os.name").lowercase(Locale.ROOT)
        return when {
            osName.contains("win") -> {
                val psScript =
                    "Add-Type -AssemblyName System.Speech; " +
                        "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                        "\$s.Speak('$safeText')"
                listOf("powershell", "-NoProfile", "-Command", psScript)
            }

            osName.contains("mac") -> listOf("say", safeText)

            else -> {
                val espeakVoice = if (langTag == CardSpeechFormatter.LANG_EN) "en" else "es"
                listOf("espeak", "-v", espeakVoice, safeText)
            }
        }
    }

    private fun sanitizeForShell(text: String): String =
        text.replace("'", " ")
            .replace("\"", " ")
            .replace("`", " ")
            .replace("$", " ")
            .replace(";", " ")
            .replace("|", " ")
            .replace("&", " ")
            .replace("\r", " ")
            .replace("\n", " ")
            .trim()
}
