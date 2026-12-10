package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "analyzed_games")
data class AnalyzedGameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val whiteName: String,
    val blackName: String,
    val event: String,
    val date: String,
    val result: String,
    val opening: String,
    val originalPgn: String,
    val totalMoves: Int,
    val whiteAccuracy: Double,
    val blackAccuracy: Double,
    val bestAccuracy: Double,
    val summaryText: String,
    val payloadJson: String,
    val depthUsed: Int,
    val presetName: String,
    val analyzedAtMillis: Long = System.currentTimeMillis()
)
