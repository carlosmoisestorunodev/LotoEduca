package com.lotoeduca.client.network

import com.lotoeduca.client.model.BoardAssignedDto
import com.lotoeduca.client.model.CardCalledDto
import com.lotoeduca.client.model.CellMarkedDto
import com.lotoeduca.client.model.ErrorDto
import com.lotoeduca.client.model.GameCountdownDto
import com.lotoeduca.client.model.GameOverDto
import com.lotoeduca.client.model.RoomStateDto

interface GameEventListener {
    fun onConnected()
    fun onDisconnected(reason: String)
    fun onRoomStateUpdated(state: RoomStateDto)
    fun onGameCountdown(countdown: GameCountdownDto)
    fun onBoardAssigned(board: BoardAssignedDto)
    fun onCardCalled(card: CardCalledDto)
    fun onCellMarked(cell: CellMarkedDto)
    fun onGameOver(result: GameOverDto)
    fun onError(error: ErrorDto)
}
