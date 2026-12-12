package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ChessAnalyzerApp
import com.example.chess.model.AnalyzedGameDetail
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.CoachExpression
import com.example.chess.model.EngineScore
import com.example.chess.pgn.BoardUiState
import com.example.chess.pgn.ChessBoardHelper
import com.example.chess.pgn.STANDARD_START_FEN
import com.example.data.UserSettings
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

import com.example.chess.model.MoveClassification

enum class ReviewTab {
    REPORT,
    MOVES
}

data class ReviewUiState(
    val game: AnalyzedGameDetail? = null,
    val isLoading: Boolean = true,
    val currentPly: Int = 0,
    val selectedTab: ReviewTab = ReviewTab.REPORT,
    val isFlipped: Boolean = false,
    val isAutoplay: Boolean = false,
    val isAutoReview: Boolean = false,
    val showSummarySheet: Boolean = false,
    val showBestMoveArrow: Boolean = true,
    val isShowingBestMove: Boolean = false,
    val isRetryMode: Boolean = false,
    val retrySolved: Boolean = false,
    val retryFeedback: String? = null,
    val exploreFen: String? = null,
    val exploreLastMove: Pair<Square, Square>? = null,
    val exploreMessage: String? = null
) {
    val currentMove: AnalyzedMove?
        get() = game?.payload?.moves?.getOrNull(currentPly - 1)

    val displayedFen: String
        get() = exploreFen
            ?: currentMove?.fenAfter
            ?: game?.payload?.initialFen
            ?: STANDARD_START_FEN

    val displayedScore: EngineScore
        get() = currentMove?.scoreAfter ?: EngineScore(0)

    val coachExpression: CoachExpression
        get() = when {
            isShowingBestMove -> CoachExpression.HAPPY
            retrySolved -> CoachExpression.EXCITED
            isRetryMode -> CoachExpression.THINKING
            exploreFen != null -> CoachExpression.THINKING
            else -> currentMove?.coachExpression ?: CoachExpression.NEUTRAL
        }

    val coachHeadline: String
        get() {
            val move = currentMove
            return when {
                isRetryMode && retrySolved -> "Great Find!"
                isRetryMode -> "Retry ${move?.san ?: "Move"}"
                isShowingBestMove && move != null -> "${move.bestMoveSan} is Best"
                exploreFen != null -> "Exploring Variation"
                move != null -> "${move.san} is ${move.classification.label}"
                else -> "Game Review"
            }
        }

    val coachBadgeClassification: MoveClassification?
        get() = when {
            isRetryMode && retrySolved -> MoveClassification.BEST
            isRetryMode -> null
            isShowingBestMove -> MoveClassification.BEST
            exploreFen != null -> null
            else -> currentMove?.classification
        }

    val coachSpeechText: String
        get() = retryFeedback ?: exploreMessage ?: currentMove?.coachExplanation ?: run {
            val g = game ?: return@run "Load a game to begin review."
            "Welcome to ${g.whiteName} versus ${g.blackName} (${g.payload.opening}). Tap Start Review or step through the moves for grandmaster feedback."
        }

    val canShowBestOrRetry: Boolean
        get() {
            val move = currentMove ?: return false
            if (move.uci.equals(move.bestMoveUci, ignoreCase = true)) return false
            return move.classification in setOf(
                MoveClassification.INACCURACY,
                MoveClassification.MISTAKE,
                MoveClassification.BLUNDER,
                MoveClassification.MISSED_WIN
            )
        }
}

class ReviewViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ChessAnalyzerApp
    private val repository = app.historyRepository
    private val settingsStore = app.settingsDataStore
    val ttsManager = app.coachTtsManager

    val userSettings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var autoplayJob: Job? = null
    private var lastLoadedGameId: Long = -1L

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { s ->
                ttsManager.updateSettings(s.coachSpeed, s.coachVoiceName)
            }
        }
    }

    fun loadGame(gameId: Long) {
        if (lastLoadedGameId == gameId && _uiState.value.game != null) return
        lastLoadedGameId = gameId
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            repository.observeGameDetail(gameId).collect { detail ->
                _uiState.value = _uiState.value.copy(
                    game = detail,
                    isLoading = false,
                    currentPly = 0,
                    selectedTab = ReviewTab.REPORT,
                    isShowingBestMove = false,
                    isRetryMode = false,
                    retrySolved = false,
                    retryFeedback = null,
                    exploreFen = null,
                    exploreLastMove = null,
                    exploreMessage = null
                )
            }
        }
    }

    fun selectTab(tab: ReviewTab) {
        _uiState.value = _uiState.value.copy(selectedTab = tab)
    }

    fun startReview() {
        val total = _uiState.value.game?.payload?.moves?.size ?: 0
        if (total == 0) return
        stopPlaybackModes()
        _uiState.value = _uiState.value.copy(selectedTab = ReviewTab.MOVES)
        goToPly(1, speakIfAuto = false)
        speakCurrentMove(autoAdvance = false)
    }

    fun goToPly(ply: Int, speakIfAuto: Boolean = true) {
        val movesCount = _uiState.value.game?.payload?.moves?.size ?: 0
        val target = ply.coerceIn(0, movesCount)
        val nextTab = if (target > 0 && _uiState.value.selectedTab == ReviewTab.REPORT) {
            ReviewTab.MOVES
        } else {
            _uiState.value.selectedTab
        }
        _uiState.value = _uiState.value.copy(
            currentPly = target,
            selectedTab = nextTab,
            isShowingBestMove = false,
            isRetryMode = false,
            retrySolved = false,
            retryFeedback = null,
            exploreFen = null,
            exploreLastMove = null,
            exploreMessage = null
        )

        if (speakIfAuto && target > 0 && userSettings.value.autoNarration && !_uiState.value.isAutoReview) {
            speakCurrentMove(autoAdvance = false)
        }
    }

    fun firstMove() {
        stopPlaybackModes()
        goToPly(0, speakIfAuto = false)
    }

    fun prevMove() {
        stopPlaybackModes()
        goToPly(_uiState.value.currentPly - 1)
    }

    fun nextMove() {
        val total = _uiState.value.game?.payload?.moves?.size ?: 0
        if (_uiState.value.currentPly < total) {
            goToPly(_uiState.value.currentPly + 1)
        }
    }

    fun lastMove() {
        stopPlaybackModes()
        val total = _uiState.value.game?.payload?.moves?.size ?: 0
        goToPly(total)
    }

    fun nextKeyMoment() {
        val moves = _uiState.value.game?.payload?.moves ?: return
        if (moves.isEmpty()) return
        stopPlaybackModes()
        val keyTypes = setOf(
            MoveClassification.BRILLIANT,
            MoveClassification.GREAT,
            MoveClassification.MISSED_WIN,
            MoveClassification.BLUNDER,
            MoveClassification.MISTAKE,
            MoveClassification.INACCURACY
        )
        val cur = _uiState.value.currentPly
        val nextKey = moves.firstOrNull { it.ply > cur && it.classification in keyTypes }
            ?: moves.firstOrNull { it.classification in keyTypes }
            ?: moves.maxByOrNull { it.winProbLoss }
        if (nextKey != null) {
            goToPly(nextKey.ply, speakIfAuto = true)
        }
    }

    fun toggleShowBest() {
        val state = _uiState.value
        val move = state.currentMove ?: return
        if (state.isShowingBestMove) {
            resetExploration()
            return
        }
        val squares = ChessBoardHelper.parseUciSquares(move.bestMoveUci) ?: return
        val promo = when (move.bestMoveUci.getOrNull(4)?.lowercaseChar()) {
            'q' -> PieceType.QUEEN
            'r' -> PieceType.ROOK
            'b' -> PieceType.BISHOP
            'n' -> PieceType.KNIGHT
            else -> PieceType.QUEEN
        }
        val applied = ChessBoardHelper.tryMakeMove(move.fenBefore, squares.first, squares.second, promo) ?: return
        val continuation = move.topLines.firstOrNull()?.pvSan?.take(4)?.joinToString(" ")
        val message = buildString {
            append("${move.bestMoveSan} was the best move")
            if (!continuation.isNullOrBlank()) {
                append(", continuing $continuation")
            }
            append(". Tap Reset or Next to continue your review.")
        }
        _uiState.value = state.copy(
            isShowingBestMove = true,
            isRetryMode = false,
            retrySolved = false,
            retryFeedback = null,
            exploreFen = applied.fenAfter,
            exploreLastMove = squares,
            exploreMessage = message
        )
    }

    fun startRetry() {
        val move = _uiState.value.currentMove ?: return
        stopPlaybackModes()
        val prompt = "Retry: Find a stronger move than ${move.san} on the board!"
        _uiState.value = _uiState.value.copy(
            isRetryMode = true,
            retrySolved = false,
            isShowingBestMove = false,
            exploreFen = move.fenBefore,
            exploreLastMove = null,
            retryFeedback = prompt,
            exploreMessage = null
        )
        if (userSettings.value.autoNarration) {
            ttsManager.speak(prompt)
        }
    }

    fun toggleFlip() {
        _uiState.value = _uiState.value.copy(isFlipped = !_uiState.value.isFlipped)
    }

    fun toggleBestMoveArrow() {
        _uiState.value = _uiState.value.copy(showBestMoveArrow = !_uiState.value.showBestMoveArrow)
    }

    fun toggleSummarySheet(show: Boolean) {
        _uiState.value = _uiState.value.copy(showSummarySheet = show)
    }

    fun toggleAutoplay() {
        val next = !_uiState.value.isAutoplay
        if (next) {
            _uiState.value = _uiState.value.copy(
                isAutoplay = true,
                isAutoReview = false,
                selectedTab = ReviewTab.MOVES
            )
            ttsManager.stop()
            autoplayJob?.cancel()
            autoplayJob = viewModelScope.launch {
                val total = _uiState.value.game?.payload?.moves?.size ?: 0
                while (isActive && _uiState.value.isAutoplay && _uiState.value.currentPly < total) {
                    delay(1150L)
                    goToPly(_uiState.value.currentPly + 1, speakIfAuto = false)
                }
                _uiState.value = _uiState.value.copy(isAutoplay = false)
            }
        } else {
            autoplayJob?.cancel()
            _uiState.value = _uiState.value.copy(isAutoplay = false)
        }
    }

    fun toggleAutoReview() {
        val next = !_uiState.value.isAutoReview
        if (next) {
            autoplayJob?.cancel()
            _uiState.value = _uiState.value.copy(
                isAutoReview = true,
                isAutoplay = false,
                selectedTab = ReviewTab.MOVES
            )
            if (_uiState.value.currentPly == 0 && (_uiState.value.game?.payload?.moves?.isNotEmpty() == true)) {
                goToPly(1, speakIfAuto = false)
            }
            speakCurrentMove(autoAdvance = true)
        } else {
            _uiState.value = _uiState.value.copy(isAutoReview = false)
            ttsManager.stop()
        }
    }

    fun speakCurrentMove(autoAdvance: Boolean = _uiState.value.isAutoReview) {
        val text = _uiState.value.coachSpeechText
        ttsManager.speak(text) {
            if (_uiState.value.isAutoReview && autoAdvance) {
                val total = _uiState.value.game?.payload?.moves?.size ?: 0
                if (_uiState.value.currentPly < total) {
                    goToPly(_uiState.value.currentPly + 1, speakIfAuto = false)
                    speakCurrentMove(autoAdvance = true)
                } else {
                    _uiState.value = _uiState.value.copy(isAutoReview = false)
                }
            }
        }
    }

    fun pauseOrResumeSpeech() {
        when {
            ttsManager.isSpeaking.value -> ttsManager.pause()
            ttsManager.isPaused.value -> ttsManager.resume()
            else -> speakCurrentMove()
        }
    }

    fun stopSpeech() {
        _uiState.value = _uiState.value.copy(isAutoReview = false)
        ttsManager.stop()
    }

    fun replaySpeech() {
        if (ttsManager.isPaused.value || ttsManager.isSpeaking.value) {
            ttsManager.replay()
        } else {
            speakCurrentMove()
        }
    }

    fun tryBoardMove(from: Square, to: Square, promotion: PieceType) {
        val state = _uiState.value
        val currentFen = state.displayedFen
        val applied = ChessBoardHelper.tryMakeMove(currentFen, from, to, promotion) ?: return

        if (state.isRetryMode && !state.retrySolved) {
            val move = state.currentMove ?: return
            val matchesBest = applied.uci.take(4).equals(move.bestMoveUci.take(4), ignoreCase = true)
            if (matchesBest) {
                val msg = "Nice find! ${applied.san} was the engine's top move."
                _uiState.value = state.copy(
                    retrySolved = true,
                    exploreFen = applied.fenAfter,
                    exploreLastMove = from to to,
                    retryFeedback = msg
                )
                if (userSettings.value.autoNarration) {
                    ttsManager.speak(msg)
                }
            } else if (applied.san == move.san) {
                _uiState.value = state.copy(
                    retryFeedback = "${applied.san} was the ${move.classification.label.lowercase()} played in the game. Try another move or tap Show Best."
                )
            } else {
                _uiState.value = state.copy(
                    retryFeedback = "${applied.san} isn't the strongest try here — ${move.bestMoveSan} is better. Keep trying or tap Show Best!"
                )
            }
            return
        }

        _uiState.value = state.copy(
            isShowingBestMove = false,
            isRetryMode = false,
            retrySolved = false,
            retryFeedback = null,
            exploreFen = applied.fenAfter,
            exploreLastMove = from to to,
            exploreMessage = "Exploring variation: ${applied.san}. Tap Reset or select a move to return to the game."
        )
    }

    fun resetExploration() {
        _uiState.value = _uiState.value.copy(
            isShowingBestMove = false,
            isRetryMode = false,
            retrySolved = false,
            retryFeedback = null,
            exploreFen = null,
            exploreLastMove = null,
            exploreMessage = null
        )
    }

    fun boardUiState(): BoardUiState = ChessBoardHelper.parseBoardState(_uiState.value.displayedFen)

    private fun stopPlaybackModes() {
        autoplayJob?.cancel()
        _uiState.value = _uiState.value.copy(isAutoplay = false, isAutoReview = false)
        ttsManager.stop()
    }

    override fun onCleared() {
        super.onCleared()
        autoplayJob?.cancel()
        ttsManager.stop()
    }
}
