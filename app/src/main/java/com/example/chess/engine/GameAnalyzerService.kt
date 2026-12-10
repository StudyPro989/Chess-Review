package com.example.chess.engine

import com.example.chess.coach.CoachExplanationGenerator
import com.example.chess.model.AnalyzedGamePayload
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.ClassificationThresholds
import com.example.chess.model.EngineLine
import com.example.chess.model.EngineScore
import com.example.chess.model.GameSummaryStats
import com.example.chess.model.ParsedPgnGame
import com.example.chess.pgn.PgnParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class GameAnalyzerService(
    private val engineGateway: ChessEngineGateway
) {
    /**
     * Analyzes every ply of a parsed PGN game using local Stockfish.
     * Evaluates each unique position once (N+1 evaluations for an N-ply game) with MultiPV=2
     * to support Best, Great, Brilliant, and Missed Win detection accurately.
     */
    suspend fun analyzeGame(
        game: ParsedPgnGame,
        depth: Int,
        thresholds: ClassificationThresholds = ClassificationThresholds(),
        onProgress: suspend (currentPly: Int, totalPlies: Int, currentMoveSan: String) -> Unit
    ): Result<AnalyzedGamePayload> {
        return try {
            val moves = game.moves
            if (moves.isEmpty()) {
                return Result.failure(IllegalArgumentException("Game has no moves to analyze."))
            }

            val totalPositions = moves.size + 1
            val positionLines = ArrayList<List<EngineLine>>(totalPositions)

            // Evaluate starting position (ply 0)
            onProgress(0, moves.size, "Opening")
            val startLines = engineGateway.evaluatePosition(
                fen = game.initialFen,
                depth = depth,
                multiPv = 2
            ).getOrThrow()
            positionLines.add(startLines)

            // Evaluate position after each ply
            for ((index, move) in moves.withIndex()) {
                currentCoroutineContext().ensureActive()
                onProgress(index + 1, moves.size, move.san)

                val linesAfter = engineGateway.evaluatePosition(
                    fen = move.fenAfter,
                    depth = depth,
                    multiPv = 2
                ).getOrThrow()
                positionLines.add(linesAfter)
            }

            // Build AnalyzedMove list from actual engine evaluations
            val analyzedMoves = moves.mapIndexed { idx, parsedMove ->
                val linesBefore = positionLines[idx]
                val linesAfter = positionLines[idx + 1]

                val bestLineBefore = linesBefore.firstOrNull()
                val secondLineBefore = linesBefore.getOrNull(1)
                val scoreBefore = bestLineBefore?.score ?: EngineScore(0)
                val scoreAfter = linesAfter.firstOrNull()?.score ?: EngineScore(0)

                val bestMoveUci = bestLineBefore?.pvUci?.firstOrNull() ?: parsedMove.uci
                val bestMoveSan = bestLineBefore?.pvSan?.firstOrNull()
                    ?: PgnParser.uciToSan(parsedMove.fenBefore, bestMoveUci)

                val outcome = MoveClassifier.classifyMove(
                    move = parsedMove,
                    scoreBefore = scoreBefore,
                    scoreAfter = scoreAfter,
                    bestLine = bestLineBefore,
                    secondBestLine = secondLineBefore,
                    thresholds = thresholds
                )

                val explanation = CoachExplanationGenerator.explainMove(
                    move = parsedMove,
                    classification = outcome.classification,
                    scoreBefore = scoreBefore,
                    scoreAfter = scoreAfter,
                    bestMoveSan = bestMoveSan,
                    bestLine = bestLineBefore,
                    lineAfterMove = linesAfter.firstOrNull()
                )

                AnalyzedMove(
                    ply = parsedMove.ply,
                    moveNumber = parsedMove.moveNumber,
                    isWhite = parsedMove.isWhite,
                    san = parsedMove.san,
                    uci = parsedMove.uci,
                    fenBefore = parsedMove.fenBefore,
                    fenAfter = parsedMove.fenAfter,
                    scoreBefore = scoreBefore,
                    scoreAfter = scoreAfter,
                    bestMoveUci = bestMoveUci,
                    bestMoveSan = bestMoveSan,
                    topLines = linesBefore,
                    winProbBefore = outcome.winProbBefore,
                    winProbAfter = outcome.winProbAfter,
                    winProbLoss = outcome.winProbLoss,
                    classification = outcome.classification,
                    coachExpression = outcome.expression,
                    coachExplanation = explanation,
                    comment = parsedMove.comment,
                    variations = parsedMove.variations,
                    isCheck = parsedMove.isCheck,
                    isCheckmate = parsedMove.isCheckmate
                )
            }

            val whiteStats = MoveClassifier.calculateSideAccuracy(analyzedMoves.filter { it.isWhite })
            val blackStats = MoveClassifier.calculateSideAccuracy(analyzedMoves.filter { !it.isWhite })
            val totalFullMoves = (analyzedMoves.size + 1) / 2

            val summaryText = CoachExplanationGenerator.generateNaturalSummary(
                game = game,
                analyzedMoves = analyzedMoves,
                whiteStats = whiteStats,
                blackStats = blackStats
            )

            Result.success(
                AnalyzedGamePayload(
                    initialFen = game.initialFen,
                    opening = game.opening,
                    moves = analyzedMoves,
                    summary = GameSummaryStats(
                        totalMoves = totalFullMoves,
                        white = whiteStats,
                        black = blackStats,
                        naturalSummary = summaryText
                    )
                )
            )
        } catch (ce: CancellationException) {
            engineGateway.stopCurrentSearch()
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
