package com.lotoeduca.client

import com.badlogic.gdx.Application
import com.lotoeduca.client.model.BoardAssignedDto
import com.lotoeduca.client.model.CardCalledDto
import com.lotoeduca.client.model.CellMarkedDto
import com.lotoeduca.client.model.ErrorDto
import com.lotoeduca.client.model.GameCountdownDto
import com.lotoeduca.client.model.GameOverDto
import com.lotoeduca.client.model.RoomStateDto
import com.lotoeduca.client.network.GameEventListener
import com.lotoeduca.client.network.LotoEducaSocketClient
import com.lotoeduca.client.network.NetworkConfig
import com.lotoeduca.client.network.StompCodec
import com.lotoeduca.client.network.UiThreadDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger

class EventDispatchTest {

    private lateinit var dispatchCount: AtomicInteger
    private lateinit var recordingListener: RecordingGameEventListener
    private lateinit var socketClient: LotoEducaSocketClient

    @BeforeEach
    fun setUp() {
        dispatchCount = AtomicInteger(0)
        recordingListener = RecordingGameEventListener()
        val syncDispatcher = UiThreadDispatcher { action ->
            dispatchCount.incrementAndGet()
            action.run()
        }
        socketClient = LotoEducaSocketClient(
            serverUrl = "ws://localhost:8080/ws",
            uiDispatcher = syncDispatcher,
            listener = recordingListener
        )
    }

    @Test
    fun `should dispatch ROOM_STATE_UPDATED via UiThreadDispatcher`() {
        val raw = stompMessage(
            """
            {
              "type": "ROOM_STATE_UPDATED",
              "timestamp": "2026-12-14T23:55:00Z",
              "payload": {
                "roomCode": "A7K9M2",
                "status": "WAITING_FOR_PLAYERS",
                "deckId": "math-multiplication",
                "intervalSeconds": 4,
                "players": [
                  { "playerId": "p-1", "name": "Carlos", "isHost": true, "markedCount": 0 },
                  { "playerId": "p-2", "name": "Sofía", "isHost": false, "markedCount": 0 }
                ]
              }
            }
            """.trimIndent()
        )

        socketClient.handleIncomingRawMessage(raw)

        assertEquals(1, dispatchCount.get())
        val state = recordingListener.lastRoomState
        assertNotNull(state)
        assertEquals("A7K9M2", state!!.roomCode)
        assertEquals("WAITING_FOR_PLAYERS", state.status)
        assertEquals("math-multiplication", state.deckId)
        assertEquals(4, state.intervalSeconds)
        assertEquals(2, state.players.size)
        assertTrue(state.players[0].isHost)
        assertEquals("Sofía", state.players[1].name)
    }

    @Test
    fun `should dispatch GAME_COUNTDOWN via UiThreadDispatcher`() {
        val raw = stompMessage(
            """{"type":"GAME_COUNTDOWN","timestamp":"2026-12-14T23:55:01Z","payload":{"secondsRemaining":3}}"""
        )

        socketClient.handleIncomingRawMessage(raw)

        assertEquals(1, dispatchCount.get())
        assertEquals(3, recordingListener.lastCountdown?.secondsRemaining)
    }

    @Test
    fun `should dispatch BOARD_ASSIGNED via UiThreadDispatcher`() {
        val raw = stompMessage(
            """
            {
              "type": "BOARD_ASSIGNED",
              "timestamp": "2026-12-14T23:55:02Z",
              "payload": {
                "roomCode": "A7K9M2",
                "cells": [
                  { "cellIndex": 0, "cardId": 1, "answer": "Hidrógeno" },
                  { "cellIndex": 1, "cardId": 41, "answer": "Estaño" }
                ]
              }
            }
            """.trimIndent()
        )

        socketClient.handleIncomingRawMessage(raw)

        assertEquals(1, dispatchCount.get())
        val board = recordingListener.lastBoard
        assertNotNull(board)
        assertEquals("A7K9M2", board!!.roomCode)
        assertEquals(2, board.cells.size)
        assertEquals("Hidrógeno", board.cells[0].answer)
        assertEquals("Estaño", board.cells[1].answer)
    }

    @Test
    fun `should dispatch CARD_CALLED via UiThreadDispatcher`() {
        val raw = stompMessage(
            """
            {
              "type": "CARD_CALLED",
              "timestamp": "2026-12-14T23:55:05Z",
              "payload": {
                "cardId": 32,
                "question": "7 × 8",
                "cardNumber": 1,
                "totalCards": 54,
                "timeLimitMs": 4000
              }
            }
            """.trimIndent()
        )

        socketClient.handleIncomingRawMessage(raw)

        assertEquals(1, dispatchCount.get())
        val card = recordingListener.lastCardCalled
        assertNotNull(card)
        assertEquals(32, card!!.cardId)
        assertEquals("7 × 8", card.question)
        assertEquals(1, card.cardNumber)
        assertEquals(54, card.totalCards)
        assertEquals(4000L, card.timeLimitMs)
    }

    @Test
    fun `should dispatch CELL_MARKED via UiThreadDispatcher`() {
        val raw = stompMessage(
            """
            {
              "type": "CELL_MARKED",
              "timestamp": "2026-12-14T23:55:06Z",
              "payload": {
                "playerId": "p-1",
                "cellIndex": 7,
                "markedCount": 3
              }
            }
            """.trimIndent()
        )

        socketClient.handleIncomingRawMessage(raw)

        assertEquals(1, dispatchCount.get())
        val marked = recordingListener.lastCellMarked
        assertNotNull(marked)
        assertEquals("p-1", marked!!.playerId)
        assertEquals(7, marked.cellIndex)
        assertEquals(3, marked.markedCount)
    }

    @Test
    fun `should dispatch GAME_OVER with standings via UiThreadDispatcher`() {
        val raw = stompMessage(
            """
            {
              "type": "GAME_OVER",
              "timestamp": "2026-12-14T23:55:20Z",
              "payload": {
                "reason": "WINNER_FOUND",
                "winnerId": "p-1",
                "winnerName": "Carlos",
                "winningLine": [0, 5, 10, 15],
                "standings": [
                  { "playerId": "p-1", "playerName": "Carlos", "markedCount": 4, "outcome": "WINNER" },
                  { "playerId": "p-2", "playerName": "Ana", "markedCount": 2, "outcome": "LOST" },
                  { "playerId": "p-3", "playerName": "Luis", "markedCount": 1, "outcome": "ABANDONED" }
                ]
              }
            }
            """.trimIndent()
        )

        socketClient.handleIncomingRawMessage(raw)

        assertEquals(1, dispatchCount.get())
        val result = recordingListener.lastGameOver
        assertNotNull(result)
        assertEquals("WINNER_FOUND", result!!.reason)
        assertEquals("p-1", result.winnerId)
        assertEquals("Carlos", result.winnerName)
        assertEquals(listOf(0, 5, 10, 15), result.winningLine)
        assertEquals(3, result.standings.size)
        assertEquals("WINNER", result.standings[0].outcome)
        assertEquals("LOST", result.standings[1].outcome)
        assertEquals("ABANDONED", result.standings[2].outcome)
        assertEquals("Luis", result.standings[2].playerName)
    }

    @Test
    fun `leaveRoom should send leave command and immediately UNSUBSCRIBE active room topic`() {
        val sentFrames = mutableListOf<String>()
        socketClient.testFrameSender = { sentFrames.add(it) }

        socketClient.subscribeToRoom("a7k9m2")
        assertEquals(1, sentFrames.size)
        val subFrame = StompCodec.decode(sentFrames[0])!!
        assertEquals("SUBSCRIBE", subFrame.command)
        assertEquals("/topic/room/A7K9M2", subFrame.headers["destination"])
        val subId = subFrame.headers["id"]
        assertNotNull(subId)

        socketClient.leaveRoom("a7k9m2")

        assertEquals(3, sentFrames.size)
        val leaveFrame = StompCodec.decode(sentFrames[1])!!
        assertEquals("SEND", leaveFrame.command)
        assertEquals("/app/room/A7K9M2/leave", leaveFrame.headers["destination"])

        val unsubFrame = StompCodec.decode(sentFrames[2])!!
        assertEquals("UNSUBSCRIBE", unsubFrame.command)
        assertEquals(subId, unsubFrame.headers["id"])
    }

    @Test
    fun `should dispatch ERROR via UiThreadDispatcher`() {
        val raw = stompMessage(
            """
            {
              "type": "ERROR",
              "timestamp": "2026-12-14T23:55:07Z",
              "payload": {
                "code": "CARD_NOT_CALLED",
                "message": "La carta de la celda 5 aún no ha sido cantada.",
                "cellIndex": 5
              }
            }
            """.trimIndent()
        )

        socketClient.handleIncomingRawMessage(raw)

        assertEquals(1, dispatchCount.get())
        val error = recordingListener.lastError
        assertNotNull(error)
        assertEquals("CARD_NOT_CALLED", error!!.code)
        assertEquals(5, error.cellIndex)
    }

    @Test
    fun `should resolve default WebSocket URL by platform and support override`() {
        assertEquals(
            NetworkConfig.DEFAULT_ANDROID_WS_URL,
            NetworkConfig.resolveWsUrl(overrideUrl = null, applicationType = Application.ApplicationType.Android)
        )
        assertEquals(
            NetworkConfig.DEFAULT_DESKTOP_WS_URL,
            NetworkConfig.resolveWsUrl(overrideUrl = null, applicationType = Application.ApplicationType.Desktop)
        )
        assertEquals(
            "ws://192.168.1.50:8080/ws",
            NetworkConfig.resolveWsUrl(overrideUrl = "ws://192.168.1.50:8080/ws", applicationType = Application.ApplicationType.Android)
        )
    }

    private fun stompMessage(jsonBody: String): String =
        "MESSAGE\ndestination:/topic/room/A7K9M2\ncontent-type:application/json\n\n$jsonBody\u0000"

    private class RecordingGameEventListener : GameEventListener {
        var connectedCount = 0
        var lastDisconnectReason: String? = null
        var lastRoomState: RoomStateDto? = null
        var lastCountdown: GameCountdownDto? = null
        var lastBoard: BoardAssignedDto? = null
        var lastCardCalled: CardCalledDto? = null
        var lastCellMarked: CellMarkedDto? = null
        var lastGameOver: GameOverDto? = null
        var lastError: ErrorDto? = null

        override fun onConnected() {
            connectedCount++
        }

        override fun onDisconnected(reason: String) {
            lastDisconnectReason = reason
        }

        override fun onRoomStateUpdated(state: RoomStateDto) {
            lastRoomState = state
        }

        override fun onGameCountdown(countdown: GameCountdownDto) {
            lastCountdown = countdown
        }

        override fun onBoardAssigned(board: BoardAssignedDto) {
            lastBoard = board
        }

        override fun onCardCalled(card: CardCalledDto) {
            lastCardCalled = card
        }

        override fun onCellMarked(cell: CellMarkedDto) {
            lastCellMarked = cell
        }

        override fun onGameOver(result: GameOverDto) {
            lastGameOver = result
        }

        override fun onError(error: ErrorDto) {
            lastError = error
        }
    }
}
