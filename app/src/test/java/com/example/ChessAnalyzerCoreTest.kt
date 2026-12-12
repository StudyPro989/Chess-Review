package com.example

import com.example.chess.coach.CoachExplanationGenerator
import com.example.chess.engine.ChessEngineGateway
import com.example.chess.engine.GameAnalyzerService
import com.example.chess.engine.MoveClassifier
import com.example.chess.model.EngineLine
import com.example.chess.model.EngineScore
import com.example.chess.model.MoveClassification
import com.example.chess.pgn.ChessBoardHelper
import com.example.chess.pgn.PgnParseResult
import com.example.chess.pgn.PgnParser
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessAnalyzerCoreTest {

    @Test
    fun `parses multi-game PGN with comments and metadata`() {
        val multiPgn = """
            [Event "Club Match"]
            [Site "Online"]
            [Date "2026.05.01"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]

            1. e4 {King's pawn opening} e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7# 1-0

            [Event "Rapid Test"]
            [White "Carol"]
            [Black "Dave"]
            [Result "0-1"]

            1. f3 e5 2. g4 Qh4# 0-1
        """.trimIndent()

        val result = PgnParser.parse(multiPgn)
        assertTrue(result is PgnParseResult.Success)
        val games = (result as PgnParseResult.Success).games
        assertEquals(2, games.size)

        assertEquals("Alice", games[0].whiteName)
        assertEquals("Bob", games[0].blackName)
        assertEquals(7, games[0].moves.size)
        assertTrue(games[0].moves.last().isCheckmate)
        assertEquals("1-0", games[0].result)

        assertEquals("Carol", games[1].whiteName)
        assertEquals(4, games[1].moves.size)
        assertTrue(games[1].moves.last().isCheckmate)
    }

    @Test
    fun `rejects invalid non-PGN text cleanly`() {
        val result = PgnParser.parse("Hello world, this is not chess notation at all.")
        assertTrue(result is PgnParseResult.Failure)
    }

    @Test
    fun `interactive board validates legal moves and checkmate`() {
        val startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        val legalFromE2 = ChessBoardHelper.legalTargetsFrom(startFen, Square.E2)
        assertTrue(Square.E4 in legalFromE2)
        assertTrue(Square.E3 in legalFromE2)
        assertFalse(Square.E5 in legalFromE2)

        // Scholar's mate final blow: Qxf7#
        val preMateFen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
        val applied = ChessBoardHelper.tryMakeMove(preMateFen, Square.H5, Square.F7, PieceType.NONE)
        assertNotNull(applied)
        assertTrue(applied!!.isCheckmate)
        assertTrue(applied.isCheck)
    }

    @Test
    fun `move classifier detects blunder and computes valid accuracy`() = runTest {
        val pgn = """
            [Event "Test Blunder"]
            [White "PlayerA"]
            [Black "PlayerB"]
            [Result "0-1"]

            1. f3 e5 2. g4 Qh4# 0-1
        """.trimIndent()

        val parsed = (PgnParser.parse(pgn) as PgnParseResult.Success).games.first()

        val f0 = parsed.initialFen
        val f1 = parsed.moves[0].fenAfter
        val f2 = parsed.moves[1].fenAfter
        val f3 = parsed.moves[2].fenAfter
        val f4 = parsed.moves[3].fenAfter

        val fakeGateway = object : ChessEngineGateway {
            override suspend fun evaluatePosition(
                fen: String,
                depth: Int,
                multiPv: Int,
                onProgress: ((EngineLine) -> Unit)?
            ): Result<List<EngineLine>> {
                val line = when (fen) {
                    f0 -> EngineLine(1, EngineScore(20), depth, listOf("e2e4"), listOf("e4"))
                    f1 -> EngineLine(1, EngineScore(-70), depth, listOf("e7e5"), listOf("e5"))
                    f2 -> EngineLine(1, EngineScore(-65), depth, listOf("d2d4"), listOf("d4"))
                    f3 -> EngineLine(1, EngineScore(-10000, mateIn = -1), depth, listOf("d8h4"), listOf("Qh4#"))
                    f4 -> EngineLine(1, EngineScore(-10000, mateIn = -1), depth, emptyList(), emptyList())
                    else -> EngineLine(1, EngineScore(0), depth, listOf("e2e4"), listOf("e4"))
                }
                return Result.success(listOf(line))
            }

            override fun stopCurrentSearch() {}
        }

        val service = GameAnalyzerService(fakeGateway)
        val analyzed = service.analyzeGame(parsed, depth = 10) { _, _, _ -> }.getOrThrow()

        assertEquals(4, analyzed.moves.size)
        val g4Move = analyzed.moves[2]
        assertEquals("g4", g4Move.san)
        assertEquals(MoveClassification.BLUNDER, g4Move.classification)
        assertTrue(g4Move.coachExplanation.isNotBlank())
        assertTrue(analyzed.summary.black.accuracy > analyzed.summary.white.accuracy)
        assertEquals(1, analyzed.summary.black.best)
    }

    @Test
    fun `win probability curve is monotonic and bounded`() {
        val equal = MoveClassifier.whiteWinProbability(EngineScore(0))
        val slightWhite = MoveClassifier.whiteWinProbability(EngineScore(150))
        val winningBlack = MoveClassifier.whiteWinProbability(EngineScore(-400))
        val mateWhite = MoveClassifier.whiteWinProbability(EngineScore(10000, mateIn = 2))

        assertEquals(0.5, equal, 0.01)
        assertTrue(slightWhite > equal)
        assertTrue(winningBlack < equal)
        assertEquals(1.0, mateWhite, 0.001)
    }

    @Test
    fun `coach spoken text expands SAN moves and evaluation shifts naturally`() {
        val raw = "Wait—Knight to f3 (Nf3) drops the evaluation (+1.45 → -0.82 (-2.27)). " +
            "Consider O-O or Nxc6+, or advancing e8=Q# instead."
        val spoken = CoachExplanationGenerator.toSpokenText(raw)

        assertFalse(spoken.contains("(Nf3)"))
        assertFalse(spoken.contains("→"))
        assertTrue(spoken.contains("evaluation shifting from plus 1.5 to minus 0.8"))
        assertTrue(spoken.contains("castles kingside"))
        assertTrue(spoken.contains("Knight takes c6, check"))
        assertTrue(spoken.contains("e8 promoting to Queen, checkmate"))
    }

    @Test
    fun `material advantage calculation handles equal and unbalanced positions`() {
        val startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        val equal = ChessBoardHelper.computeMaterialAdvantage(startFen)
        assertEquals(0, equal.whiteAdvantage)
        assertEquals(0, equal.blackAdvantage)

        // White up a rook (+5) and a pawn (+1) -> +6
        val whiteUpFen = "4k3/8/8/8/8/8/4P3/4K2R w - - 0 1"
        val adv = ChessBoardHelper.computeMaterialAdvantage(whiteUpFen)
        assertEquals(6, adv.whiteAdvantage)
        assertEquals(0, adv.blackAdvantage)
    }
}
