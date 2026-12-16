package com.lotoeduca.client

import com.lotoeduca.client.model.BoardCellDto
import com.lotoeduca.client.model.CardCalledDto
import com.lotoeduca.client.model.PlayerSummaryDto
import com.lotoeduca.client.ui.state.GameBoardViewState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GameBoardViewStateTest {

    private fun sampleCells(): List<BoardCellDto> =
        (0 until 16).reversed().map { idx ->
            BoardCellDto(cellIndex = idx, cardId = idx + 1, answer = "Resp ${idx + 1}")
        }

    private fun samplePlayers(): List<PlayerSummaryDto> = listOf(
        PlayerSummaryDto("p-1", "Carlos", isHost = true, markedCount = 0),
        PlayerSummaryDto("p-2", "Ana", isHost = false, markedCount = 0)
    )

    @Test
    fun `should store 16 cells ordered sequentially and initially unmarked`() {
        val state = GameBoardViewState(
            roomCode = "A7K9M2",
            cells = sampleCells(),
            localPlayerId = "p-1",
            localPlayerName = "Carlos",
            players = samplePlayers()
        )

        assertEquals(16, state.cells.size)
        for (i in 0 until 16) {
            assertEquals(i, state.cells[i].cellIndex)
            assertFalse(state.isCellMarked(i))
        }
        assertEquals("Carta 0/54", state.deckCounterLabel())
    }

    @Test
    fun `should mark individual cells without affecting neighboring cells`() {
        val state = GameBoardViewState(
            roomCode = "A7K9M2",
            cells = sampleCells(),
            localPlayerId = "p-1",
            localPlayerName = "Carlos",
            players = samplePlayers()
        )

        state.markCell(5)
        state.markCell(10)

        assertTrue(state.isCellMarked(5))
        assertTrue(state.isCellMarked(10))
        assertFalse(state.isCellMarked(4))
        assertFalse(state.isCellMarked(6))
        assertFalse(state.isCellMarked(9))
        assertFalse(state.isCellMarked(11))
        assertEquals(setOf(5, 10), state.markedCellIndices())

        assertThrows(IllegalArgumentException::class.java) { state.markCell(-1) }
        assertThrows(IllegalArgumentException::class.java) { state.markCell(16) }
    }

    @Test
    fun `should track player progress and called card counter independently`() {
        val state = GameBoardViewState(
            roomCode = "A7K9M2",
            cells = sampleCells(),
            localPlayerId = "p-1",
            localPlayerName = "Carlos",
            players = samplePlayers()
        )

        state.onCardCalled(CardCalledDto(cardId = 32, question = "7 × 8", cardNumber = 7, totalCards = 54, timeLimitMs = 4000L))
        assertEquals("Carta 7/54", state.deckCounterLabel())
        assertEquals("7 × 8", state.currentCard?.question)

        state.updatePlayerProgress("p-1", 3)
        state.updatePlayerProgress("p-2", 2)

        assertEquals(3, state.getPlayerMarkedCount("p-1"))
        assertEquals(2, state.getPlayerMarkedCount("p-2"))
        assertEquals(0, state.getPlayerMarkedCount("p-unknown"))

        val finalSummary = state.playersWithFinalProgress()
        assertEquals(3, finalSummary.first { it.playerId == "p-1" }.markedCount)
        assertEquals(2, finalSummary.first { it.playerId == "p-2" }.markedCount)
    }

    @Test
    fun `should format player progress out of 16 and deck progress with remaining cards`() {
        val state = GameBoardViewState(
            roomCode = "A7K9M2",
            cells = sampleCells(),
            localPlayerId = "p-1",
            localPlayerName = "Carlos",
            players = samplePlayers()
        )

        assertEquals("Carlos: 7/16", state.formatPlayerProgress("Carlos", 7))
        assertEquals("Cantadas: 0/54  |  Quedan: 54", state.formatDeckProgress())

        state.onCardCalled(CardCalledDto(cardId = 10, question = "6 × 7", cardNumber = 37, totalCards = 54, timeLimitMs = 5000L))
        assertEquals("Cantadas: 37/54  |  Quedan: 17", state.formatDeckProgress())

        state.onCardCalled(CardCalledDto(cardId = 54, question = "13 × 13", cardNumber = 54, totalCards = 54, timeLimitMs = 5000L))
        assertEquals("Cantadas: 54/54  |  Quedan: 0", state.formatDeckProgress())
    }
}
