package com.example.chess.engine

import com.example.chess.model.ClassificationThresholds
import com.example.chess.model.CoachExpression
import com.example.chess.model.EngineLine
import com.example.chess.model.EngineScore
import com.example.chess.model.MoveClassification
import com.example.chess.model.ParsedMove
import com.example.chess.model.SideBreakdown
import com.example.chess.model.AnalyzedMove
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

object MoveClassifier {

    /**
     * Converts an EngineScore (White's perspective) into White's win probability in [0.0, 1.0].
     * Uses the standard logistic chess win-expectancy curve.
     */
    fun whiteWinProbability(score: EngineScore): Double {
        score.mateIn?.let { mate ->
            return if (mate > 0) 1.0 else 0.0
        }
        val cp = score.centipawns.coerceIn(-2000, 2000)
        return 1.0 / (1.0 + exp(-0.00368208 * cp))
    }

    /**
     * Win probability from the moving player's perspective in [0.0, 1.0].
     */
    fun moverWinProbability(scoreWhitePerspective: EngineScore, isWhite: Boolean): Double {
        val whiteProb = whiteWinProbability(scoreWhitePerspective)
        return if (isWhite) whiteProb else (1.0 - whiteProb)
    }

    /**
     * Classifies a move using actual engine evaluations, position context, best move,
     * second-best engine line (MultiPV), and sacrifice/tactical checks.
     */
    fun classifyMove(
        move: ParsedMove,
        scoreBefore: EngineScore,
        scoreAfter: EngineScore,
        bestLine: EngineLine?,
        secondBestLine: EngineLine?,
        thresholds: ClassificationThresholds = ClassificationThresholds()
    ): ClassificationOutcome {
        val isWhite = move.isWhite
        val winBefore = moverWinProbability(scoreBefore, isWhite)
        val winAfter = moverWinProbability(scoreAfter, isWhite)
        val winLoss = (winBefore - winAfter).coerceAtLeast(0.0)

        val bestMoveUci = bestLine?.pvUci?.firstOrNull()?.lowercase() ?: move.uci
        val isEngineFirstChoice = move.uci.equals(bestMoveUci, ignoreCase = true)

        // Book move check: early opening ply with minimal eval drop and not a mate blunder
        if (move.ply <= thresholds.bookMaxPly &&
            winLoss <= 0.035 &&
            scoreBefore.mateIn == null &&
            scoreAfter.mateIn == null &&
            kotlin.math.abs(scoreAfter.centipawns) < 160
        ) {
            return ClassificationOutcome(
                winProbBefore = winBefore,
                winProbAfter = winAfter,
                winProbLoss = winLoss,
                classification = MoveClassification.BOOK,
                expression = CoachExpression.NEUTRAL
            )
        }

        // Check for Missed Win: had forced mate or massive winning edge (>= 0.85 win prob) and dropped significantly
        val moverHadMate = scoreBefore.mateIn != null &&
            ((isWhite && scoreBefore.mateIn > 0) || (!isWhite && scoreBefore.mateIn < 0))
        val moverDeliveredMate = move.isCheckmate || (scoreAfter.mateIn != null &&
            ((isWhite && scoreAfter.mateIn > 0) || (!isWhite && scoreAfter.mateIn < 0)))

        if ((moverHadMate && !moverDeliveredMate && winAfter < 0.85) ||
            (winBefore >= 0.88 && winAfter <= 0.68 && !isEngineFirstChoice)
        ) {
            return ClassificationOutcome(
                winProbBefore = winBefore,
                winProbAfter = winAfter,
                winProbLoss = winLoss,
                classification = MoveClassification.MISSED_WIN,
                expression = CoachExpression.SURPRISED
            )
        }

        // Brilliant (!!): Near-best move involving a genuine material sacrifice that preserves/creates strong play
        val isSacrifice = isMaterialSacrifice(move)
        if (isSacrifice && winLoss <= 0.025 && winAfter >= 0.45 && winBefore <= 0.92) {
            return ClassificationOutcome(
                winProbBefore = winBefore,
                winProbAfter = winAfter,
                winProbLoss = winLoss,
                classification = MoveClassification.BRILLIANT,
                expression = CoachExpression.EXCITED
            )
        }

        // Great (!): Engine's only strong move (clear gap over second-best line) in a sharp position
        val secondWinProb = secondBestLine?.let { moverWinProbability(it.score, isWhite) }
        val gapOverSecond = if (secondWinProb != null) (winBefore - secondWinProb) else 0.0
        if ((isEngineFirstChoice || winLoss <= thresholds.bestMaxWinLoss) &&
            gapOverSecond >= 0.12 &&
            winBefore in 0.25..0.88
        ) {
            return ClassificationOutcome(
                winProbBefore = winBefore,
                winProbAfter = winAfter,
                winProbLoss = winLoss,
                classification = MoveClassification.GREAT,
                expression = CoachExpression.EXCITED
            )
        }

        // Best move
        if (isEngineFirstChoice || winLoss <= thresholds.bestMaxWinLoss || move.isCheckmate) {
            return ClassificationOutcome(
                winProbBefore = winBefore,
                winProbAfter = winAfter,
                winProbLoss = if (isEngineFirstChoice) 0.0 else winLoss,
                classification = MoveClassification.BEST,
                expression = CoachExpression.HAPPY
            )
        }

        // Standard context-aware buckets: don't punish small inaccuracies in already completely won/lost games as harshly
        val contextScale = when {
            winBefore > 0.95 && winAfter > 0.88 -> 0.55 // Already completely winning
            winBefore < 0.08 && winAfter < 0.08 -> 0.55 // Already completely lost
            else -> 1.0
        }
        val effectiveLoss = winLoss * contextScale

        val (classification, expression) = when {
            effectiveLoss <= thresholds.excellentMaxWinLoss ->
                MoveClassification.EXCELLENT to CoachExpression.HAPPY
            effectiveLoss <= thresholds.goodMaxWinLoss ->
                MoveClassification.GOOD to CoachExpression.NEUTRAL
            effectiveLoss <= thresholds.inaccuracyMaxWinLoss ->
                MoveClassification.INACCURACY to CoachExpression.THINKING
            effectiveLoss <= thresholds.mistakeMaxWinLoss ->
                MoveClassification.MISTAKE to CoachExpression.CONFUSED
            else ->
                MoveClassification.BLUNDER to CoachExpression.DISAPPOINTED
        }

        return ClassificationOutcome(
            winProbBefore = winBefore,
            winProbAfter = winAfter,
            winProbLoss = winLoss,
            classification = classification,
            expression = expression
        )
    }

    /**
     * Calculates Chess.com-style move accuracy in [0.0, 100.0] for one side from their analyzed moves.
     */
    fun calculateSideAccuracy(moves: List<AnalyzedMove>): SideBreakdown {
        if (moves.isEmpty()) return SideBreakdown()

        val perMoveAccuracies = moves.map { m ->
            val lossPercent = (m.winProbLoss * 100.0).coerceAtLeast(0.0)
            val raw = 103.1668 * exp(-0.04354 * lossPercent) - 3.1669
            raw.coerceIn(0.0, 100.0)
        }

        // Harmonic/weighted blend slightly favoring non-trivial middlegame moves while staying intuitive
        val avgAccuracy = perMoveAccuracies.average().coerceIn(0.0, 100.0)

        return SideBreakdown(
            accuracy = (avgAccuracy * 10.0).toInt() / 10.0,
            brilliant = moves.count { it.classification == MoveClassification.BRILLIANT },
            great = moves.count { it.classification == MoveClassification.GREAT },
            best = moves.count { it.classification == MoveClassification.BEST },
            excellent = moves.count { it.classification == MoveClassification.EXCELLENT },
            good = moves.count { it.classification == MoveClassification.GOOD },
            book = moves.count { it.classification == MoveClassification.BOOK },
            inaccuracy = moves.count { it.classification == MoveClassification.INACCURACY },
            mistake = moves.count { it.classification == MoveClassification.MISTAKE },
            blunder = moves.count { it.classification == MoveClassification.BLUNDER },
            missedWin = moves.count { it.classification == MoveClassification.MISSED_WIN }
        )
    }

    private fun isMaterialSacrifice(move: ParsedMove): Boolean {
        return try {
            val boardBefore = Board().apply { loadFromFen(move.fenBefore) }
            val boardAfter = Board().apply { loadFromFen(move.fenAfter) }
            val moverSide = if (move.isWhite) Side.WHITE else Side.BLACK
            val oppSide = moverSide.flip()

            val materialBefore = materialBalance(boardBefore, moverSide)
            val materialAfter = materialBalance(boardAfter, moverSide)

            // Check if moved piece lands on a square attacked by a lower-value or defended opponent piece
            val movedSquare = com.github.bhlangonijr.chesslib.Square.fromValue(
                move.uci.substring(2, 4).uppercase()
            )
            val movedPiece = boardAfter.getPiece(movedSquare)
            val movedValue = pieceValue(movedPiece.pieceType)
            val isPieceExposed = movedValue >= 3 && boardAfter.squareAttackedBy(movedSquare, oppSide) != 0L

            (materialAfter < materialBefore && movedValue >= 3) || (isPieceExposed && !move.isCheck)
        } catch (_: Exception) {
            false
        }
    }

    private fun materialBalance(board: Board, perspective: Side): Int {
        var score = 0
        for (sq in com.github.bhlangonijr.chesslib.Square.entries) {
            if (sq == com.github.bhlangonijr.chesslib.Square.NONE) continue
            val piece = board.getPiece(sq)
            if (piece == Piece.NONE) continue
            val value = pieceValue(piece.pieceType)
            if (piece.pieceSide == perspective) score += value else score -= value
        }
        return score
    }

    private fun pieceValue(type: PieceType): Int = when (type) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT, PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        PieceType.KING, PieceType.NONE -> 0
    }
}

data class ClassificationOutcome(
    val winProbBefore: Double,
    val winProbAfter: Double,
    val winProbLoss: Double,
    val classification: MoveClassification,
    val expression: CoachExpression
)
