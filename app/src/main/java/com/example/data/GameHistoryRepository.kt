package com.example.data

import com.example.chess.model.AnalysisPreset
import com.example.chess.model.AnalyzedGameDetail
import com.example.chess.model.AnalyzedGamePayload
import com.example.chess.model.ParsedPgnGame
import com.example.data.db.AnalyzedGameDao
import com.example.data.db.AnalyzedGameEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.max

data class DashboardMetrics(
    val totalGames: Int = 0,
    val averageAccuracy: Double = 0.0,
    val bestAccuracy: Double = 0.0,
    val recentGames: List<AnalyzedGameEntity> = emptyList()
)

@Serializable
data class ExportedGameJson(
    val white: String,
    val black: String,
    val event: String,
    val date: String,
    val result: String,
    val opening: String,
    val depthUsed: Int,
    val preset: String,
    val payload: AnalyzedGamePayload
)

class GameHistoryRepository(
    private val dao: AnalyzedGameDao
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    val gamesNewestFirst: Flow<List<AnalyzedGameEntity>> = dao.observeAllGamesNewest()
    val gamesOldestFirst: Flow<List<AnalyzedGameEntity>> = dao.observeAllGamesOldest()

    val dashboardMetrics: Flow<DashboardMetrics> = dao.observeAllGamesNewest().map { list ->
        if (list.isEmpty()) {
            DashboardMetrics()
        } else {
            val allAccuracies = list.flatMap { listOf(it.whiteAccuracy, it.blackAccuracy) }
            val avg = allAccuracies.average()
            val best = list.maxOf { it.bestAccuracy }
            DashboardMetrics(
                totalGames = list.size,
                averageAccuracy = (avg * 10.0).toInt() / 10.0,
                bestAccuracy = (best * 10.0).toInt() / 10.0,
                recentGames = list.take(6)
            )
        }
    }

    fun observeGameDetail(id: Long): Flow<AnalyzedGameDetail?> =
        dao.observeGameById(id).map { entity -> entity?.toDetail() }

    suspend fun getGameDetail(id: Long): AnalyzedGameDetail? =
        dao.getGameById(id)?.toDetail()

    suspend fun saveAnalyzedGame(
        game: ParsedPgnGame,
        payload: AnalyzedGamePayload,
        depthUsed: Int,
        preset: AnalysisPreset
    ): Long {
        val whiteAcc = payload.summary.white.accuracy
        val blackAcc = payload.summary.black.accuracy
        val entity = AnalyzedGameEntity(
            whiteName = game.whiteName,
            blackName = game.blackName,
            event = game.event,
            date = game.date,
            result = game.result,
            opening = game.opening,
            originalPgn = game.rawPgn,
            totalMoves = payload.summary.totalMoves,
            whiteAccuracy = whiteAcc,
            blackAccuracy = blackAcc,
            bestAccuracy = max(whiteAcc, blackAcc),
            summaryText = payload.summary.naturalSummary,
            payloadJson = json.encodeToString(payload),
            depthUsed = depthUsed,
            presetName = preset.displayName,
            analyzedAtMillis = System.currentTimeMillis()
        )
        return dao.insertGame(entity)
    }

    suspend fun deleteGame(id: Long) = dao.deleteGameById(id)

    suspend fun clearAll() = dao.clearAllGames()

    fun exportAnalysisJson(detail: AnalyzedGameDetail): String {
        val wrapper = ExportedGameJson(
            white = detail.whiteName,
            black = detail.blackName,
            event = detail.event,
            date = detail.date,
            result = detail.result,
            opening = detail.payload.opening,
            depthUsed = detail.depthUsed,
            preset = detail.presetName,
            payload = detail.payload
        )
        return json.encodeToString(wrapper)
    }

    private fun AnalyzedGameEntity.toDetail(): AnalyzedGameDetail? {
        return runCatching {
            val payload = json.decodeFromString<AnalyzedGamePayload>(payloadJson)
            AnalyzedGameDetail(
                id = id,
                whiteName = whiteName,
                blackName = blackName,
                event = event,
                date = date,
                result = result,
                originalPgn = originalPgn,
                depthUsed = depthUsed,
                presetName = presetName,
                analyzedAtMillis = analyzedAtMillis,
                payload = payload
            )
        }.getOrNull()
    }
}
