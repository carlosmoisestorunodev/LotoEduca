package com.lotoeduca.client.ui.state

import com.lotoeduca.client.model.BoardCellDto
import com.lotoeduca.client.model.CardCalledDto
import com.lotoeduca.client.model.PlayerSummaryDto

class GameBoardViewState(
    val roomCode: String,
    cells: List<BoardCellDto>,
    val localPlayerId: String?,
    val localPlayerName: String,
    players: List<PlayerSummaryDto>
) {
    val cells: List<BoardCellDto> = cells.sortedBy { it.cellIndex }
    val players: List<PlayerSummaryDto> = players.toList()

    private val markedIndices: MutableSet<Int> = LinkedHashSet()
    private val progressByPlayerId: MutableMap<String, Int> = LinkedHashMap()

    var currentCard: CardCalledDto? = null
        private set

    init {
        for (player in this.players) {
            progressByPlayerId[player.playerId] = player.markedCount
        }
    }

    fun isCellMarked(cellIndex: Int): Boolean = markedIndices.contains(cellIndex)

    fun markCell(cellIndex: Int) {
        require(cellIndex in 0 until TOTAL_CELLS) {
            "cellIndex must be between 0 and ${TOTAL_CELLS - 1}, got: $cellIndex"
        }
        markedIndices.add(cellIndex)
    }

    fun markedCellIndices(): Set<Int> = markedIndices.toSet()

    fun updatePlayerProgress(playerId: String, markedCount: Int) {
        progressByPlayerId[playerId] = markedCount.coerceAtLeast(0)
    }

    fun getPlayerMarkedCount(playerId: String): Int = progressByPlayerId[playerId] ?: 0

    fun playerProgress(): Map<String, Int> = progressByPlayerId.toMap()

    fun onCardCalled(card: CardCalledDto) {
        currentCard = card
    }

    fun deckCounterLabel(): String {
        val card = currentCard
        return if (card != null) {
            "Carta ${card.cardNumber}/${card.totalCards}"
        } else {
            "Carta 0/$DEFAULT_TOTAL_CARDS"
        }
    }

    fun formatPlayerProgress(playerName: String, markedCount: Int): String =
        "$playerName: $markedCount/$TOTAL_CELLS"

    fun formatDeckProgress(): String {
        val card = currentCard ?: return "Cantadas: 0/$DEFAULT_TOTAL_CARDS  |  Quedan: $DEFAULT_TOTAL_CARDS"
        val remaining = (card.totalCards - card.cardNumber).coerceAtLeast(0)
        return "Cantadas: ${card.cardNumber}/${card.totalCards}  |  Quedan: $remaining"
    }

    fun playersWithFinalProgress(): List<PlayerSummaryDto> =
        players.map { player ->
            player.copy(markedCount = getPlayerMarkedCount(player.playerId))
        }

    companion object {
        const val TOTAL_CELLS = 16
        const val DEFAULT_TOTAL_CARDS = 54
    }
}
