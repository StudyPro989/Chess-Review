package com.example.chess.coach

import com.example.chess.model.AnalyzedMove
import com.example.chess.model.EngineLine
import com.example.chess.model.EngineScore
import com.example.chess.model.MoveClassification
import com.example.chess.model.ParsedMove
import com.example.chess.model.ParsedPgnGame
import com.example.chess.model.SideBreakdown
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import kotlin.math.abs

object CoachExplanationGenerator {

    fun explainMove(
        move: ParsedMove,
        classification: MoveClassification,
        scoreBefore: EngineScore,
        scoreAfter: EngineScore,
        bestMoveSan: String,
        bestLine: EngineLine?,
        lineAfterMove: EngineLine?
    ): String {
        val sideName = if (move.isWhite) "White" else "Black"
        val playedDesc = describeMoveHuman(move.san, move.fenBefore, move.uci)
        val bestDesc = describeMoveHuman(bestMoveSan, move.fenBefore, bestLine?.pvUci?.firstOrNull())

        val evalAfterStr = scoreAfter.formatDisplay()
        val opponentBestReply = lineAfterMove?.pvSan?.firstOrNull()
        val bestContinuation = bestLine?.pvSan?.drop(1)?.take(2)?.joinToString(" ")
        val replyLine = lineAfterMove?.pvSan?.take(2)?.joinToString(" ")

        // Detect actual material change or tactical state on boardAfter
        val tacticalFact = detectActualTacticalFact(move)

        return when (classification) {
            MoveClassification.BOOK -> {
                "$sideName plays $playedDesc, following standard opening theory. The position remains balanced at $evalAfterStr."
            }

            MoveClassification.BRILLIANT -> {
                val mateNote = if (scoreAfter.mateIn != null) "creating a forced mating net" else "seizing a decisive initiative ($evalAfterStr)"
                buildString {
                    append("Remarkable calculation. $playedDesc is a brilliant sacrifice, $mateNote. ")
                    if (tacticalFact.isNotBlank()) append("$tacticalFact ")
                    if (!bestContinuation.isNullOrBlank()) {
                        append("After best play, the engine expects $bestContinuation.")
                    }
                }.trim()
            }

            MoveClassification.GREAT -> {
                buildString {
                    append("Precise finding. $playedDesc was the only move to preserve the advantage at $evalAfterStr. ")
                    if (tacticalFact.isNotBlank()) append("$tacticalFact ")
                    if (!bestContinuation.isNullOrBlank()) {
                        append("Play can continue with $bestContinuation.")
                    }
                }.trim()
            }

            MoveClassification.BEST -> {
                buildString {
                    append("$sideName plays $playedDesc, the engine's top choice ($evalAfterStr). ")
                    if (move.isCheckmate) {
                        append("This delivers checkmate and concludes the game.")
                    } else if (tacticalFact.isNotBlank()) {
                        append(tacticalFact)
                    } else if (!bestContinuation.isNullOrBlank()) {
                        append("The main continuation is $bestContinuation.")
                    }
                }.trim()
            }

            MoveClassification.EXCELLENT -> {
                buildString {
                    append("$playedDesc is a strong, disciplined move ($evalAfterStr). ")
                    if (!bestMoveSan.equals(move.san, ignoreCase = true)) {
                        append("$bestDesc was slightly more accurate, ")
                    }
                    append("keeping the position solid.")
                }.trim()
            }

            MoveClassification.GOOD -> {
                buildString {
                    append("$playedDesc is a reasonable move, leaving the evaluation at $evalAfterStr. ")
                    if (!bestMoveSan.equals(move.san, ignoreCase = true)) {
                        append("$bestDesc offered slightly better piece coordination.")
                    }
                }.trim()
            }

            MoveClassification.INACCURACY -> {
                val swing = formatEvalShift(scoreBefore, scoreAfter)
                buildString {
                    append("$playedDesc is a slight inaccuracy ($swing, now $evalAfterStr). ")
                    append("$bestDesc was stronger")
                    if (!bestContinuation.isNullOrBlank()) {
                        append(", leading toward $bestContinuation")
                    }
                    append(". ")
                    if (!opponentBestReply.isNullOrBlank()) {
                        append("Your opponent can now respond accurately with $opponentBestReply.")
                    }
                }.trim()
            }

            MoveClassification.MISTAKE -> {
                val swing = formatEvalShift(scoreBefore, scoreAfter)
                buildString {
                    append("Careful here. $playedDesc is a mistake that shifts the evaluation ($swing to $evalAfterStr). ")
                    append("You should have played $bestDesc")
                    if (!bestContinuation.isNullOrBlank()) {
                        append(" followed by $bestContinuation")
                    }
                    append(" to maintain control. ")
                    if (!replyLine.isNullOrBlank()) {
                        append("This allows the opponent to gain an edge via $replyLine.")
                    }
                }.trim()
            }

            MoveClassification.BLUNDER -> {
                val swing = formatEvalShift(scoreBefore, scoreAfter)
                val threatClause = when {
                    scoreAfter.mateIn != null -> "this permits a forced checkmate sequence"
                    !replyLine.isNullOrBlank() -> "your opponent can punish this with $replyLine"
                    else -> "this concedes decisive material or initiative"
                }
                buildString {
                    append("Wait—$playedDesc is a serious blunder ($swing to $evalAfterStr), as $threatClause. ")
                    append("$bestDesc was required to keep the position intact")
                    if (!bestContinuation.isNullOrBlank()) {
                        append(" ($bestContinuation)")
                    }
                    append(".")
                }.trim()
            }

            MoveClassification.MISSED_WIN -> {
                buildString {
                    append("An opportunity slipped away. While $playedDesc keeps play going ($evalAfterStr), ")
                    append("$bestDesc was a winning continuation")
                    if (!bestContinuation.isNullOrBlank()) {
                        append(" with $bestContinuation")
                    }
                    append(". ")
                    if (!opponentBestReply.isNullOrBlank()) {
                        append("Now the opponent gets back into the game with $opponentBestReply.")
                    }
                }.trim()
            }
        }
    }

    fun generateNaturalSummary(
        game: ParsedPgnGame,
        analyzedMoves: List<AnalyzedMove>,
        whiteStats: SideBreakdown,
        blackStats: SideBreakdown
    ): String {
        val whiteAccuracy = String.format("%.1f", whiteStats.accuracy)
        val blackAccuracy = String.format("%.1f", blackStats.accuracy)

        val turningPoint = analyzedMoves.maxByOrNull { it.winProbLoss }
        val brilliantCount = whiteStats.brilliant + blackStats.brilliant
        val totalBlunders = whiteStats.blunder + blackStats.blunder

        return buildString {
            append("${game.whiteName} (${whiteAccuracy}% accuracy) faced ${game.blackName} (${blackAccuracy}% accuracy) in the ${game.opening}, finishing ${game.result}. ")
            if (brilliantCount > 0) {
                append("The game featured $brilliantCount brilliant tactical resource${if (brilliantCount > 1) "s" else ""}. ")
            }
            if (turningPoint != null && turningPoint.winProbLoss >= 0.12) {
                val actor = if (turningPoint.isWhite) game.whiteName else game.blackName
                append("A pivotal moment occurred on move ${turningPoint.moveNumber} when $actor played ${turningPoint.san} (${turningPoint.classification.label.lowercase()}), where ${turningPoint.bestMoveSan} was preferred. ")
            }
            if (totalBlunders == 0 && (whiteStats.mistake + blackStats.mistake) <= 2) {
                append("Overall, both sides demonstrated calm, disciplined technique with very few tactical errors.")
            } else {
                append("White recorded ${whiteStats.mistake} mistake(s) and ${whiteStats.blunder} blunder(s), while Black had ${blackStats.mistake} mistake(s) and ${blackStats.blunder} blunder(s).")
            }
        }.trim()
    }

    private fun describeMoveHuman(san: String, fenBefore: String, uci: String?): String {
        val clean = san.trimEnd('+', '#')
        if (clean == "O-O") return "castling kingside (O-O)"
        if (clean == "O-O-O") return "castling queenside (O-O-O)"

        val pieceName = when {
            clean.startsWith("K") -> "King"
            clean.startsWith("Q") -> "Queen"
            clean.startsWith("R") -> "Rook"
            clean.startsWith("B") -> "Bishop"
            clean.startsWith("N") -> "Knight"
            else -> "Pawn"
        }

        val destSquare = uci?.takeIf { it.length >= 4 }?.substring(2, 4)
            ?: Regex("""([a-h][1-8])""").findAll(clean).lastOrNull()?.value
            ?: clean

        val isCapture = clean.contains("x")
        val action = if (isCapture) "captures on" else "to"
        return "$pieceName $action $destSquare ($san)"
    }

    private fun formatEvalShift(before: EngineScore, after: EngineScore): String {
        if (before.mateIn != null || after.mateIn != null) {
            return "${before.formatDisplay()} → ${after.formatDisplay()}"
        }
        val diff = (after.centipawns - before.centipawns) / 100.0
        val sign = if (diff >= 0) "+" else ""
        return "${before.formatDisplay()} → ${after.formatDisplay()} ($sign${String.format("%.2f", diff)})"
    }

    private fun detectActualTacticalFact(move: ParsedMove): String {
        return try {
            val boardAfter = Board().apply { loadFromFen(move.fenAfter) }
            when {
                move.isCheckmate -> "Checkmate is delivered immediately."
                move.isCheck -> "It places the opponent's king in check."
                move.isCastle -> "The king moves to safety while activating the rook."
                move.isPromotion -> "Pawn promotion transforms the material balance."
                move.isCapture -> {
                    val boardBefore = Board().apply { loadFromFen(move.fenBefore) }
                    val targetSq = Square.fromValue(move.uci.substring(2, 4).uppercase())
                    val capturedPiece = boardBefore.getPiece(targetSq)
                    if (capturedPiece != Piece.NONE && capturedPiece.pieceType != PieceType.PAWN) {
                        "It captures the opponent's ${capturedPiece.pieceType.name.lowercase()}."
                    } else ""
                }
                boardAfter.isDraw -> "The position reaches a theoretical draw."
                else -> ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Converts visual coach text (containing SAN notation and numeric eval shifts)
     * into smooth, natural spoken English for Android TextToSpeech.
     */
    fun toSpokenText(visualText: String): String {
        var text = visualText.trim()
        if (text.isBlank()) return ""

        // Remove redundant parenthetical raw SAN echoes like "Knight to f3 (Nf3)" or "(O-O)"
        text = text.replace(
            Regex("""\s*\((?:O-O-O|O-O|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?)\)"""),
            ""
        )

        // Expand evaluation shifts like "(+1.45 → -0.82 (-2.27))" or "(+1.45 → -0.82 to -2.27)"
        text = text.replace(
            Regex("""\(([^()→]+)\s*→\s*([^()\s]+)(?:\s*\([^)]+\))?\)""")
        ) { match ->
            val from = speakScoreToken(match.groupValues[1].trim())
            val to = speakScoreToken(match.groupValues[2].trim())
            "(evaluation shifting from $from to $to)"
        }

        // Replace standalone arrow shifts like "+1.45 → -0.82"
        text = text.replace(
            Regex("""([+-]?(?:M\d+|\d+(?:\.\d+)?))\s*→\s*([+-]?(?:M\d+|\d+(?:\.\d+)?))""")
        ) { match ->
            val from = speakScoreToken(match.groupValues[1])
            val to = speakScoreToken(match.groupValues[2])
            "from $from to $to"
        }

        // Expand parenthetical single scores like "(+0.45)" or "(-M2)"
        text = text.replace(
            Regex("""\(\s*([+-]?(?:M\d+|\d+\.\d+))\s*\)""")
        ) { match ->
            ", evaluated at ${speakScoreToken(match.groupValues[1])}"
        }

        // Replace inline "now +0.45" or "at -1.20" scores
        text = text.replace(
            Regex("""\b(now|at|to)\s+([+-]?(?:M\d+|\d+\.\d+))(?=[.,;\s]|$)""")
        ) { match ->
            "${match.groupValues[1]} ${speakScoreToken(match.groupValues[2])}"
        }

        // Expand castling
        text = text.replace(Regex("""\bO-O-O([+#])?""")) { match ->
            "castles queenside" + speakCheckSuffix(match.groupValues[1])
        }
        text = text.replace(Regex("""\bO-O([+#])?""")) { match ->
            "castles kingside" + speakCheckSuffix(match.groupValues[1])
        }

        // Expand piece moves like Nf3, Bxe5+, Qxd8#, Nbd2, R1e4
        text = text.replace(
            Regex("""\b([KQRBN])([a-h1-8]{0,2})(x?)([a-h][1-8])(=[QRBN])?([+#])?""")
        ) { match ->
            val piece = speakPiece(match.groupValues[1][0])
            val capture = match.groupValues[3] == "x"
            val dest = match.groupValues[4]
            val promo = match.groupValues[5]
            val check = match.groupValues[6]
            buildString {
                append(piece)
                append(if (capture) " takes " else " to ")
                append(dest)
                if (promo.isNotEmpty()) {
                    append(", promoting to ").append(speakPiece(promo[1]))
                }
                append(speakCheckSuffix(check))
            }
        }

        // Expand pawn captures like exd5, gxf7+
        text = text.replace(
            Regex("""\b([a-h])x([a-h][1-8])(=[QRBN])?([+#])?""")
        ) { match ->
            val file = match.groupValues[1]
            val dest = match.groupValues[2]
            val promo = match.groupValues[3]
            val check = match.groupValues[4]
            buildString {
                append("$file takes $dest")
                if (promo.isNotEmpty()) {
                    append(", promoting to ").append(speakPiece(promo[1]))
                }
                append(speakCheckSuffix(check))
            }
        }

        // Expand pawn promotions like e8=Q#
        text = text.replace(
            Regex("""\b([a-h][18])=([QRBN])([+#])?""")
        ) { match ->
            "${match.groupValues[1]} promoting to ${speakPiece(match.groupValues[2][0])}${speakCheckSuffix(match.groupValues[3])}"
        }

        // Smooth punctuation for warmer cadence
        text = text
            .replace("Wait—", "Wait. ")
            .replace("—", ", ")
            .replace(" ,", ",")
            .replace("  ", " ")
            .trim()

        return text
    }

    private fun speakPiece(ch: Char): String = when (ch) {
        'K' -> "King"
        'Q' -> "Queen"
        'R' -> "Rook"
        'B' -> "Bishop"
        'N' -> "Knight"
        else -> "Pawn"
    }

    private fun speakCheckSuffix(suffix: String): String = when (suffix) {
        "+" -> ", check"
        "#" -> ", checkmate"
        else -> ""
    }

    private fun speakScoreToken(token: String): String {
        val t = token.trim()
        if (t.contains("M")) {
            val moves = t.filter { it.isDigit() }.ifEmpty { "1" }
            val side = if (t.startsWith("-")) "for Black" else "for White"
            return "mate in $moves $side"
        }
        val num = t.toDoubleOrNull() ?: return t
        val rounded = String.format("%.1f", abs(num)).removeSuffix(".0")
        return when {
            abs(num) < 0.15 -> "equal"
            num > 0 -> "plus $rounded"
            else -> "minus $rounded"
        }
    }
}

