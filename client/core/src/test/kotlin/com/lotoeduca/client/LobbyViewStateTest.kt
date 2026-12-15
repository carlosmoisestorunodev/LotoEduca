package com.lotoeduca.client

import com.lotoeduca.client.model.PlayerSummaryDto
import com.lotoeduca.client.model.RoomStateDto
import com.lotoeduca.client.ui.state.LobbyViewState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LobbyViewStateTest {

    @Test
    fun `canStartGame should return false for non-host even with 2 or more players`() {
        val room = RoomStateDto(
            roomCode = "A7K9M2",
            status = "WAITING_FOR_PLAYERS",
            deckId = "math-multiplication",
            intervalSeconds = 5,
            players = listOf(
                PlayerSummaryDto("p-1", "Carlos", isHost = true, markedCount = 0),
                PlayerSummaryDto("p-2", "Ana", isHost = false, markedCount = 0)
            )
        )
        val state = LobbyViewState(roomState = room, localPlayerName = "Ana", localPlayerId = "p-2")

        assertFalse(state.isLocalPlayerHost())
        assertFalse(state.canStartGame())
        assertEquals("Jugadores (2/4)", state.playerCountLabel())
    }

    @Test
    fun `canStartGame should return false for host with only 1 player`() {
        val room = RoomStateDto(
            roomCode = "A7K9M2",
            status = "WAITING_FOR_PLAYERS",
            deckId = "chemistry-elements",
            intervalSeconds = 5,
            players = listOf(
                PlayerSummaryDto("p-1", "Carlos", isHost = true, markedCount = 0)
            )
        )
        val state = LobbyViewState(roomState = room, localPlayerName = "Carlos", localPlayerId = "p-1")

        assertTrue(state.isLocalPlayerHost())
        assertFalse(state.canStartGame())
        assertEquals("Jugadores (1/4)", state.playerCountLabel())
    }

    @Test
    fun `canStartGame should return true for host with 2 to 4 players`() {
        for (count in 2..4) {
            val players = (1..count).map { i ->
                PlayerSummaryDto("p-$i", "Player$i", isHost = (i == 1), markedCount = 0)
            }
            val room = RoomStateDto(
                roomCode = "A7K9M2",
                status = "WAITING_FOR_PLAYERS",
                deckId = "english-verbs",
                intervalSeconds = 3,
                players = players
            )
            val state = LobbyViewState(roomState = room, localPlayerName = "Player1", localPlayerId = "p-1")

            assertTrue(state.isLocalPlayerHost())
            assertTrue(state.canStartGame(), "Expected canStartGame() == true for $count players")
            assertEquals("Jugadores ($count/4)", state.playerCountLabel())
        }
    }

    @Test
    fun `should map all three official deckIds bidirectionally and expose valid intervals`() {
        assertEquals("Tablas de Multiplicar", LobbyViewState.labelForDeckId("math-multiplication"))
        assertEquals("Elementos Químicos", LobbyViewState.labelForDeckId("chemistry-elements"))
        assertEquals("Irregular Verbs", LobbyViewState.labelForDeckId("english-verbs"))

        assertEquals("math-multiplication", LobbyViewState.deckIdForLabel("Tablas de Multiplicar"))
        assertEquals("chemistry-elements", LobbyViewState.deckIdForLabel("Elementos Químicos"))
        assertEquals("english-verbs", LobbyViewState.deckIdForLabel("Irregular Verbs"))
        assertNull(LobbyViewState.deckIdForLabel("Desconocido"))

        assertEquals(listOf(3, 5, 10), LobbyViewState.INTERVAL_OPTIONS)
    }
}
