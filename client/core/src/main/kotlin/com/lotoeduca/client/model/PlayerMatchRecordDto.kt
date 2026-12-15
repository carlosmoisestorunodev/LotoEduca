package com.lotoeduca.client.model

data class PlayerMatchRecordDto(
    val playerId: String = "",
    val playerName: String = "",
    val markedCount: Int = 0,
    val outcome: String = ""
)
