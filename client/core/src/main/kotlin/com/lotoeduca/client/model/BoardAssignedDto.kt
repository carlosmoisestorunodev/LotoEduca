package com.lotoeduca.client.model

data class BoardAssignedDto(
    val roomCode: String = "",
    val cells: List<BoardCellDto> = emptyList()
)
