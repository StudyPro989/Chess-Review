package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AnalyzedGameDao {

    @Query("SELECT * FROM analyzed_games ORDER BY analyzedAtMillis DESC")
    fun observeAllGamesNewest(): Flow<List<AnalyzedGameEntity>>

    @Query("SELECT * FROM analyzed_games ORDER BY analyzedAtMillis ASC")
    fun observeAllGamesOldest(): Flow<List<AnalyzedGameEntity>>

    @Query("SELECT * FROM analyzed_games WHERE id = :id")
    fun observeGameById(id: Long): Flow<AnalyzedGameEntity?>

    @Query("SELECT * FROM analyzed_games WHERE id = :id")
    suspend fun getGameById(id: Long): AnalyzedGameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGame(entity: AnalyzedGameEntity): Long

    @Query("DELETE FROM analyzed_games WHERE id = :id")
    suspend fun deleteGameById(id: Long)

    @Query("DELETE FROM analyzed_games")
    suspend fun clearAllGames()
}
