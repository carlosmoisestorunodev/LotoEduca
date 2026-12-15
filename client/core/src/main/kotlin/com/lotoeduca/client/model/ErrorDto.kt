package com.lotoeduca.client.model

data class ErrorDto(
    val code: String = "",
    val message: String = "",
    val cellIndex: Int? = null
)
