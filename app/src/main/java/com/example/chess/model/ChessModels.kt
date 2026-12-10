package com.example.chess.model

import kotlinx.serialization.Serializable

@Serializable
enum class MoveClassification(
    val symbol: String,
    val label: String
) {
    BRILLIANT("!!", "Brilliant"),
    GREAT("!", "Great"),
    BEST("★", "Best"),
    EXCELLENT("✓", "Excellent"),
    GOOD("○", "Good"),
    BOOK("📖", "Book"),
    INACCURACY("?!", "Inaccuracy"),
    MISTAKE("?", "Mistake"),
    BLUNDER("??", "Blunder"),
    MISSED_WIN("⊗", "Missed Win")
}

@Serializable
enum class CoachExpression {
    HAPPY,
    EXCITED,
    SURPRISED,
    THINKING,
    CONFUSED,
    DISAPPOINTED,
    NEUTRAL
}

@Serializable
enum class AnalysisPreset(
    val displayName: String,
    val defaultDepth: Int,
    val description: String
) {
    FAST("Fast Review", 10, "Depth 10 · Quick overview"),
    BALANCED("Balanced", 13, "Depth 13 · Recommended speed & accuracy"),
    DEEP("Deep Analysis", 16, "Depth 16 · Master-level precision")
}

enum class BoardTheme(
    val displayName: String
) {
    CYBER_NAVY("Cyber Navy"),
    CLASSIC_SLATE("Classic Slate"),
    EMERALD_TOURNAMENT("Emerald"),
    WARM_WALNUT("Warm Walnut")
}

enum class PieceTheme(
    val displayName: String
) {
    NEO_VECTOR("Neo Vector"),
    CLASSIC_STAUNTON("Classic Staunton"),
    HIGH_CONTRAST("High Contrast")
}

@Serializable
data class ClassificationThresholds(
    val bookMaxPly: Int = 8,
    val bestMaxWinLoss: Double = 0.015,
    val excellentMaxWinLoss: Double = 0.04,
    val goodMaxWinLoss: Double = 0.08,
    val inaccuracyMaxWinLoss: Double = 0.14,
    val mistakeMaxWinLoss: Double = 0.24
)

@Serializable
data class EngineScore(
    val centipawns: Int = 0,
    val mateIn: Int? = null
) {
    /** Normalized display string from White's perspective, e.g. +1.45, -0.30, M3, -M2 */
    fun formatDisplay(): String {
        mateIn?.let { m ->
            return if (m > 0) "M$m" else "-M${kotlin.math.abs(m)}"
        }
        val pawns = centipawns / 100.0
        return if (pawns >= 0) String.format("+%.2f", pawns) else String.format("%.2f", pawns)
    }

    /** Clamped pawn value in [-10f, 10f] for evaluation bar and graph */
    fun toEvalGraphValue(): Float {
        mateIn?.let { m ->
            return if (m > 0) 10f else -10f
        }
        return (centipawns / 100f).coerceIn(-10f, 10f)
    }
}

@Serializable
data class EngineLine(
    val multiPvIndex: Int,
    val score: EngineScore,
    val depth: Int,
    val pvUci: List<String>,
    val pvSan: List<String>
)

@Serializable
data class ParsedMove(
    val ply: Int,
    val moveNumber: Int,
    val isWhite: Boolean,
    val san: String,
    val uci: String,
    val fenBefore: String,
    val fenAfter: String,
    val comment: String? = null,
    val variations: List<String> = emptyList(),
    val isCheck: Boolean = false,
    val isCheckmate: Boolean = false,
    val isCapture: Boolean = false,
    val isCastle: Boolean = false,
    val isPromotion: Boolean = false
)

@Serializable
data class ParsedPgnGame(
    val indexInFile: Int,
    val whiteName: String,
    val blackName: String,
    val event: String,
    val site: String,
    val date: String,
    val round: String,
    val result: String,
    val opening: String,
    val initialFen: String,
    val rawPgn: String,
    val moves: List<ParsedMove>
)

@Serializable
data class AnalyzedMove(
    val ply: Int,
    val moveNumber: Int,
    val isWhite: Boolean,
    val san: String,
    val uci: String,
    val fenBefore: String,
    val fenAfter: String,
    val scoreBefore: EngineScore,
    val scoreAfter: EngineScore,
    val bestMoveUci: String,
    val bestMoveSan: String,
    val topLines: List<EngineLine>,
    val winProbBefore: Double,
    val winProbAfter: Double,
    val winProbLoss: Double,
    val classification: MoveClassification,
    val coachExpression: CoachExpression,
    val coachExplanation: String,
    val comment: String? = null,
    val variations: List<String> = emptyList(),
    val isCheck: Boolean = false,
    val isCheckmate: Boolean = false
)

@Serializable
data class SideBreakdown(
    val accuracy: Double = 0.0,
    val brilliant: Int = 0,
    val great: Int = 0,
    val best: Int = 0,
    val excellent: Int = 0,
    val good: Int = 0,
    val book: Int = 0,
    val inaccuracy: Int = 0,
    val mistake: Int = 0,
    val blunder: Int = 0,
    val missedWin: Int = 0
)

@Serializable
data class GameSummaryStats(
    val totalMoves: Int,
    val white: SideBreakdown,
    val black: SideBreakdown,
    val naturalSummary: String
)

@Serializable
data class AnalyzedGamePayload(
    val initialFen: String,
    val opening: String,
    val moves: List<AnalyzedMove>,
    val summary: GameSummaryStats
)

data class AnalyzedGameDetail(
    val id: Long,
    val whiteName: String,
    val blackName: String,
    val event: String,
    val date: String,
    val result: String,
    val originalPgn: String,
    val depthUsed: Int,
    val presetName: String,
    val analyzedAtMillis: Long,
    val payload: AnalyzedGamePayload
)

sealed interface AnalysisProgressState {
    data object Idle : AnalysisProgressState
    data object Parsing : AnalysisProgressState
    data class Analyzing(
        val gameTitle: String,
        val currentPly: Int,
        val totalPlies: Int,
        val depth: Int,
        val currentMoveSan: String
    ) : AnalysisProgressState {
        val fraction: Float
            get() = if (totalPlies <= 0) 0f else (currentPly.toFloat() / totalPlies.toFloat()).coerceIn(0f, 1f)
    }
    data class Completed(val gameId: Long) : AnalysisProgressState
    data object Cancelled : AnalysisProgressState
    data class Error(val message: String) : AnalysisProgressState
}
