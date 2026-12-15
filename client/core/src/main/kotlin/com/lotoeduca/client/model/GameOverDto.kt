package com.lotoeduca.client.model

data class GameOverDto(
    val reason: String = "",
    val winnerId: String? = null,
    val winnerName: String? = null,
    val winningLine: List<Int>? = null,
    val standings: List<PlayerMatchRecordDto> = emptyList()
)
