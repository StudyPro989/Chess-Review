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

data class ReviewUiState(
    val game: AnalyzedGameDetail? = null,
    val isLoading: Boolean = true,
    val currentPly: Int = 0,
    val isFlipped: Boolean = false,
    val isAutoplay: Boolean = false,
    val isAutoReview: Boolean = false,
    val showSummarySheet: Boolean = false,
    val showBestMoveArrow: Boolean = true,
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
        get() = if (exploreFen != null) {
            CoachExpression.THINKING
        } else {
            currentMove?.coachExpression ?: CoachExpression.NEUTRAL
        }

    val coachSpeechText: String
        get() = exploreMessage ?: currentMove?.coachExplanation ?: run {
            val g = game ?: return@run "Load a game to begin review."
            "Welcome to ${g.whiteName} versus ${g.blackName} (${g.payload.opening}). Step through the moves or start Auto Review for spoken grandmaster analysis."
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
                    exploreFen = null,
                    exploreLastMove = null,
                    exploreMessage = null
                )
            }
        }
    }

    fun goToPly(ply: Int, speakIfAuto: Boolean = true) {
        val movesCount = _uiState.value.game?.payload?.moves?.size ?: 0
        val target = ply.coerceIn(0, movesCount)
        _uiState.value = _uiState.value.copy(
            currentPly = target,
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
            _uiState.value = _uiState.value.copy(isAutoplay = true, isAutoReview = false)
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
            _uiState.value = _uiState.value.copy(isAutoReview = true, isAutoplay = false)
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
        val currentFen = _uiState.value.displayedFen
        val applied = ChessBoardHelper.tryMakeMove(currentFen, from, to, promotion) ?: return
        _uiState.value = _uiState.value.copy(
            exploreFen = applied.fenAfter,
            exploreLastMove = from to to,
            exploreMessage = "Exploring variation: ${applied.san}. Tap Reset Board or select any move in the list to return to the game."
        )
    }

    fun resetExploration() {
        _uiState.value = _uiState.value.copy(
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
