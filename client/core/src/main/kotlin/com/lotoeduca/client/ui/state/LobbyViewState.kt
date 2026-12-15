package com.lotoeduca.client.ui.state

import com.lotoeduca.client.model.PlayerSummaryDto
import com.lotoeduca.client.model.RoomStateDto

data class DeckOption(
    val deckId: String,
    val label: String
)

data class LobbyViewState(
    val roomState: RoomStateDto,
    val localPlayerName: String,
    val localPlayerId: String? = null
) {
    fun localPlayer(): PlayerSummaryDto? {
        if (!localPlayerId.isNullOrBlank()) {
            roomState.players.firstOrNull { it.playerId == localPlayerId }?.let { return it }
        }
        val normalizedLocal = localPlayerName.trim()
        return roomState.players.firstOrNull { it.name.trim().equals(normalizedLocal, ignoreCase = true) }
    }

    fun isLocalPlayerHost(): Boolean = localPlayer()?.isHost == true

    fun canStartGame(): Boolean = isLocalPlayerHost() && roomState.players.size >= MIN_PLAYERS_TO_START

    fun playerCountLabel(): String = "Jugadores (${roomState.players.size}/$MAX_PLAYERS)"

    fun deckLabel(): String = labelForDeckId(roomState.deckId)

    fun withUpdatedRoomState(updated: RoomStateDto): LobbyViewState {
        val resolvedId = localPlayerId ?: updated.players
            .firstOrNull { it.name.trim().equals(localPlayerName.trim(), ignoreCase = true) }
            ?.playerId
        return copy(roomState = updated, localPlayerId = resolvedId)
    }

    companion object {
        const val MIN_PLAYERS_TO_START = 2
        const val MAX_PLAYERS = 4

        val INTERVAL_OPTIONS: List<Int> = listOf(3, 5, 10)

        val DECK_OPTIONS: List<DeckOption> = listOf(
            DeckOption("math-multiplication", "Tablas de Multiplicar"),
            DeckOption("chemistry-elements", "Elementos Químicos"),
            DeckOption("english-verbs", "Irregular Verbs")
        )

        private val LABEL_BY_DECK_ID: Map<String, String> = DECK_OPTIONS.associate { it.deckId to it.label }
        private val DECK_ID_BY_LABEL: Map<String, String> = DECK_OPTIONS.associate { it.label to it.deckId }

        fun labelForDeckId(deckId: String): String = LABEL_BY_DECK_ID[deckId] ?: deckId

        fun deckIdForLabel(label: String): String? = DECK_ID_BY_LABEL[label]
    }
}
