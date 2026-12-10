package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ChessAnalyzerApp
import com.example.chess.model.AnalyzedGameDetail
import com.example.chess.model.EngineLine
import com.example.chess.model.EngineScore
import com.example.chess.pgn.BoardUiState
import com.example.chess.pgn.ChessBoardHelper
import com.example.chess.pgn.STANDARD_START_FEN
import com.example.data.UserSettings
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VariationStep(
    val san: String,
    val uci: String,
    val fenAfter: String,
    val from: Square,
    val to: Square
)

data class AnalysisUiState(
    val game: AnalyzedGameDetail? = null,
    val basePly: Int = 0,
    val baseFen: String = STANDARD_START_FEN,
    val variationStack: List<VariationStep> = emptyList(),
    val isFlipped: Boolean = false,
    val engineDepth: Int = 14,
    val multiPvCount: Int = 3,
    val showArrows: Boolean = true,
    val isSearching: Boolean = false,
    val liveLines: List<EngineLine> = emptyList(),
    val errorMessage: String? = null
) {
    val activeFen: String
        get() = variationStack.lastOrNull()?.fenAfter ?: baseFen

    val activeScore: EngineScore
        get() = liveLines.firstOrNull()?.score ?: EngineScore(0)

    val lastMoveSquares: Pair<Square, Square>?
        get() {
            val varStep = variationStack.lastOrNull()
            if (varStep != null) return varStep.from to varStep.to
            val move = game?.payload?.moves?.getOrNull(basePly - 1) ?: return null
            return ChessBoardHelper.parseUciSquares(move.uci)
        }
}

class AnalysisViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ChessAnalyzerApp
    private val repository = app.historyRepository
    private val settingsStore = app.settingsDataStore
    private val engineManager = app.stockfishEngine

    val userSettings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _uiState = MutableStateFlow(AnalysisUiState())
    val uiState: StateFlow<AnalysisUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var loadedKey: Pair<Long?, String?>? = null

    fun initAnalysis(gameId: Long?, initialFen: String?) {
        val key = gameId to initialFen
        if (loadedKey == key) return
        loadedKey = key

        viewModelScope.launch {
            val detail = gameId?.let { repository.getGameDetail(it) }
            val startFen = initialFen?.takeIf { it.isNotBlank() }
                ?: detail?.payload?.initialFen
                ?: STANDARD_START_FEN

            val matchingPly = if (detail != null && initialFen != null) {
                detail.payload.moves.indexOfFirst { it.fenAfter == initialFen }.let { idx ->
                    if (idx >= 0) idx + 1 else 0
                }
            } else 0

            _uiState.value = _uiState.value.copy(
                game = detail,
                basePly = matchingPly,
                baseFen = startFen,
                variationStack = emptyList(),
                engineDepth = userSettings.value.engineDepth
            )
            runEngineEvaluation()
        }
    }

    fun selectGamePly(ply: Int) {
        val detail = _uiState.value.game ?: return
        val moves = detail.payload.moves
        val clamped = ply.coerceIn(0, moves.size)
        val fen = if (clamped == 0) detail.payload.initialFen else moves[clamped - 1].fenAfter
        _uiState.value = _uiState.value.copy(
            basePly = clamped,
            baseFen = fen,
            variationStack = emptyList()
        )
        runEngineEvaluation()
    }

    fun tryMakeVariationMove(from: Square, to: Square, promotion: PieceType) {
        val activeFen = _uiState.value.activeFen
        val applied = ChessBoardHelper.tryMakeMove(activeFen, from, to, promotion) ?: return
        val step = VariationStep(
            san = applied.san,
            uci = applied.uci,
            fenAfter = applied.fenAfter,
            from = from,
            to = to
        )
        _uiState.value = _uiState.value.copy(
            variationStack = _uiState.value.variationStack + step
        )
        runEngineEvaluation()
    }

    fun playEngineLineMove(uci: String) {
        val squares = ChessBoardHelper.parseUciSquares(uci) ?: return
        val promo = when (uci.getOrNull(4)?.lowercaseChar()) {
            'q' -> PieceType.QUEEN
            'r' -> PieceType.ROOK
            'b' -> PieceType.BISHOP
            'n' -> PieceType.KNIGHT
            else -> PieceType.NONE
        }
        tryMakeVariationMove(squares.first, squares.second, promo)
    }

    fun undoVariationMove() {
        val stack = _uiState.value.variationStack
        if (stack.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(variationStack = stack.dropLast(1))
            runEngineEvaluation()
        }
    }

    fun resetVariation() {
        if (_uiState.value.variationStack.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(variationStack = emptyList())
            runEngineEvaluation()
        }
    }

    fun setEngineDepth(depth: Int) {
        _uiState.value = _uiState.value.copy(engineDepth = depth.coerceIn(6, 20))
        runEngineEvaluation()
    }

    fun setMultiPv(count: Int) {
        _uiState.value = _uiState.value.copy(multiPvCount = count.coerceIn(1, 3))
        runEngineEvaluation()
    }

    fun toggleFlip() {
        _uiState.value = _uiState.value.copy(isFlipped = !_uiState.value.isFlipped)
    }

    fun toggleArrows() {
        _uiState.value = _uiState.value.copy(showArrows = !_uiState.value.showArrows)
    }

    fun runEngineEvaluation() {
        searchJob?.cancel()
        engineManager.stopCurrentSearch()
        val fen = _uiState.value.activeFen
        val depth = _uiState.value.engineDepth
        val multiPv = _uiState.value.multiPvCount

        searchJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearching = true, errorMessage = null)
            val linesByPv = mutableMapOf<Int, EngineLine>()
            val result = engineManager.evaluatePosition(
                fen = fen,
                depth = depth,
                multiPv = multiPv
            ) { infoLine ->
                linesByPv[infoLine.multiPvIndex] = infoLine
                _uiState.value = _uiState.value.copy(
                    liveLines = linesByPv.values.sortedBy { it.multiPvIndex }
                )
            }
            result.fold(
                onSuccess = { finalLines ->
                    _uiState.value = _uiState.value.copy(
                        isSearching = false,
                        liveLines = finalLines
                    )
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSearching = false,
                        errorMessage = err.message ?: "Unable to analyze position."
                    )
                }
            )
        }
    }

    fun boardUiState(): BoardUiState = ChessBoardHelper.parseBoardState(_uiState.value.activeFen)

    override fun onCleared() {
        super.onCleared()
        searchJob?.cancel()
        engineManager.stopCurrentSearch()
    }
}
