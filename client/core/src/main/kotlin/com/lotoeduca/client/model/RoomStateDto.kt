package com.lotoeduca.client.model

data class RoomStateDto(
    val roomCode: String = "",
    val status: String = "",
    val deckId: String = "",
    val intervalSeconds: Int = 5,
    val players: List<PlayerSummaryDto> = emptyList()
)
