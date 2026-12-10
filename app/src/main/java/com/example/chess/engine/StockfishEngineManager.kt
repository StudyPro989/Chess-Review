package com.example.chess.engine

import com.example.chess.model.EngineLine
import com.example.chess.model.EngineScore
import com.example.chess.pgn.PgnParser
import fr.axl_lvy.stockfish_multiplatform.Score
import fr.axl_lvy.stockfish_multiplatform.SearchInfo
import fr.axl_lvy.stockfish_multiplatform.StockfishEngine
import fr.axl_lvy.stockfish_multiplatform.getStockfish
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Abstraction over local Stockfish UCI engine for clean execution and unit testing.
 */
interface ChessEngineGateway {
    suspend fun evaluatePosition(
        fen: String,
        depth: Int,
        multiPv: Int = 1,
        onProgress: ((EngineLine) -> Unit)? = null
    ): Result<List<EngineLine>>

    fun stopCurrentSearch()
}

/**
 * Genuine local Stockfish UCI engine powered by bundled native JNI libraries (`libstockfishjni.so` + NNUE).
 */
class StockfishEngineManager : ChessEngineGateway {

    private val engineMutex = Mutex()

    @Volatile
    private var activeEngine: StockfishEngine? = null

    @Volatile
    private var currentMultiPv: Int = -1

    override suspend fun evaluatePosition(
        fen: String,
        depth: Int,
        multiPv: Int,
        onProgress: ((EngineLine) -> Unit)?
    ): Result<List<EngineLine>> = withContext(Dispatchers.Default) {
        engineMutex.withLock {
            runCatching {
                val engine = getOrInitEngine()
                val clampedDepth = depth.coerceIn(4, 22)
                val clampedMultiPv = multiPv.coerceIn(1, 3)

                if (currentMultiPv != clampedMultiPv) {
                    engine.setOption("MultiPV", clampedMultiPv.toString())
                    currentMultiPv = clampedMultiPv
                }

                engine.setPosition(fen)

                val whiteToMove = fen.split(" ").getOrNull(1) != "b"
                val latestByPv = linkedMapOf<Int, EngineLine>()

                val result = engine.search(
                    depth = clampedDepth,
                    onInfo = { info ->
                        val parsed = mapSearchInfo(info, fen, whiteToMove)
                        if (parsed != null) {
                            latestByPv[parsed.multiPvIndex] = parsed
                            onProgress?.invoke(parsed)
                        }
                    }
                )

                // Ensure any info in final SearchResult is also captured
                result.info.forEach { info ->
                    val parsed = mapSearchInfo(info, fen, whiteToMove)
                    if (parsed != null) {
                        val existing = latestByPv[parsed.multiPvIndex]
                        if (existing == null || parsed.depth >= existing.depth) {
                            latestByPv[parsed.multiPvIndex] = parsed
                        }
                    }
                }

                // Fallback if terminal position (checkmate / stalemate) returned empty PV
                if (latestByPv.isEmpty()) {
                    val terminalScore = evaluateTerminalBoardScore(fen)
                    listOf(
                        EngineLine(
                            multiPvIndex = 1,
                            score = terminalScore,
                            depth = clampedDepth,
                            pvUci = emptyList(),
                            pvSan = emptyList()
                        )
                    )
                } else {
                    latestByPv.values.sortedBy { it.multiPvIndex }
                }
            }.recoverCatching { throwable ->
                // Reset cached instance if native engine closed unexpectedly
                activeEngine = null
                currentMultiPv = -1
                throw IllegalStateException(
                    "Stockfish engine error: ${throwable.message ?: "Unable to evaluate position"}",
                    throwable
                )
            }
        }
    }

    override fun stopCurrentSearch() {
        runCatching { activeEngine?.stop() }
    }

    private suspend fun getOrInitEngine(): StockfishEngine {
        val current = activeEngine
        if (current != null && !current.isClosed) {
            return current
        }
        val initialized = getStockfish()
        activeEngine = initialized
        return initialized
    }

    private fun mapSearchInfo(
        info: SearchInfo,
        fen: String,
        whiteToMove: Boolean
    ): EngineLine? {
        val scoreObj = info.score ?: return null
        val pv = info.pv
        if (pv.isEmpty()) return null

        // Stockfish UCI reports score from side-to-move perspective; normalize to White's perspective
        val normalizedScore = when (scoreObj) {
            is Score.Cp -> {
                val cp = if (whiteToMove) scoreObj.centipawns else -scoreObj.centipawns
                EngineScore(centipawns = cp, mateIn = null)
            }
            is Score.Mate -> {
                val m = if (whiteToMove) scoreObj.moves else -scoreObj.moves
                EngineScore(centipawns = if (m > 0) 10000 else -10000, mateIn = m)
            }
            else -> return null
        }

        val pvSan = PgnParser.pvUciToSan(fen, pv, maxMoves = 6)
        return EngineLine(
            multiPvIndex = info.multiPV ?: 1,
            score = normalizedScore,
            depth = info.depth ?: 1,
            pvUci = pv,
            pvSan = pvSan
        )
    }

    private fun evaluateTerminalBoardScore(fen: String): EngineScore {
        return try {
            val board = com.github.bhlangonijr.chesslib.Board()
            board.loadFromFen(fen)
            if (board.isMated) {
                // Side to move is checkmated
                val mate = if (board.sideToMove == com.github.bhlangonijr.chesslib.Side.WHITE) -1 else 1
                EngineScore(centipawns = if (mate > 0) 10000 else -10000, mateIn = mate)
            } else {
                EngineScore(centipawns = 0, mateIn = null)
            }
        } catch (_: Exception) {
            EngineScore(centipawns = 0, mateIn = null)
        }
    }
}
