package com.lotoeduca.client.model

data class CardCalledDto(
    val cardId: Int = 0,
    val question: String = "",
    val cardNumber: Int = 0,
    val totalCards: Int = 54,
    val timeLimitMs: Long = 4000L
)
