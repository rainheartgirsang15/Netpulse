package com.example.data.model

data class ServerWithHistory(
    val server: ServerTargetEntity,
    val recentChecks: List<CheckHistoryEntity> = emptyList()
)
