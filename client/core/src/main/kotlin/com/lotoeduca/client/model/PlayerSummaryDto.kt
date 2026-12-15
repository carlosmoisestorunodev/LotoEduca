package com.lotoeduca.client.model

data class PlayerSummaryDto(
    val playerId: String = "",
    val name: String = "",
    val isHost: Boolean = false,
    val markedCount: Int = 0
)
