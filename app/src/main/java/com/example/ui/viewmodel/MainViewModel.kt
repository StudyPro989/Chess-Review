package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ChessAnalyzerApp
import com.example.chess.model.AnalysisPreset
import com.example.chess.model.AnalysisProgressState
import com.example.chess.model.ClassificationThresholds
import com.example.chess.model.ParsedPgnGame
import com.example.chess.pgn.PgnParseResult
import com.example.chess.pgn.PgnParser
import com.example.data.DashboardMetrics
import com.example.data.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeUiState(
    val pendingGamesToPick: List<ParsedPgnGame> = emptyList(),
    val selectedPreset: AnalysisPreset = AnalysisPreset.BALANCED,
    val customDepth: Int = AnalysisPreset.BALANCED.defaultDepth,
    val showPastePgnDialog: Boolean = false,
    val errorMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ChessAnalyzerApp
    private val repository = app.historyRepository
    private val settingsStore = app.settingsDataStore
    private val analyzerService = app.gameAnalyzerService
    private val engineManager = app.stockfishEngine

    val dashboardMetrics: StateFlow<DashboardMetrics> = repository.dashboardMetrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    val userSettings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _analysisProgress = MutableStateFlow<AnalysisProgressState>(AnalysisProgressState.Idle)
    val analysisProgress: StateFlow<AnalysisProgressState> = _analysisProgress.asStateFlow()

    private var analysisJob: Job? = null

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { settings ->
                if (_analysisProgress.value is AnalysisProgressState.Idle) {
                    _uiState.value = _uiState.value.copy(
                        selectedPreset = settings.analysisPreset,
                        customDepth = settings.engineDepth
                    )
                }
            }
        }
    }

    fun onPgnUriSelected(uri: Uri) {
        viewModelScope.launch {
            _analysisProgress.value = AnalysisProgressState.Parsing
            val rawText = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (rawText.isNullOrBlank()) {
                _analysisProgress.value = AnalysisProgressState.Idle
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Could not read the selected file or the file is empty."
                )
                return@launch
            }
            handleRawPgnText(rawText)
        }
    }

    fun onPgnTextSubmitted(rawText: String) {
        _uiState.value = _uiState.value.copy(showPastePgnDialog = false)
        viewModelScope.launch {
            _analysisProgress.value = AnalysisProgressState.Parsing
            handleRawPgnText(rawText)
        }
    }

    private suspend fun handleRawPgnText(rawText: String) {
        val parseResult = withContext(Dispatchers.Default) {
            PgnParser.parse(rawText, app.cacheDir)
        }
        _analysisProgress.value = AnalysisProgressState.Idle
        when (parseResult) {
            is PgnParseResult.Failure -> {
                _uiState.value = _uiState.value.copy(errorMessage = parseResult.errorMessage)
            }
            is PgnParseResult.Success -> {
                _uiState.value = _uiState.value.copy(
                    pendingGamesToPick = parseResult.games,
                    errorMessage = null
                )
            }
        }
    }

    fun selectPreset(preset: AnalysisPreset) {
        _uiState.value = _uiState.value.copy(
            selectedPreset = preset,
            customDepth = preset.defaultDepth
        )
    }

    fun updateCustomDepth(depth: Int) {
        _uiState.value = _uiState.value.copy(customDepth = depth.coerceIn(6, 20))
    }

    fun startAnalyzingGame(game: ParsedPgnGame) {
        val preset = _uiState.value.selectedPreset
        val depth = _uiState.value.customDepth
        _uiState.value = _uiState.value.copy(pendingGamesToPick = emptyList(), errorMessage = null)

        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _analysisProgress.value = AnalysisProgressState.Analyzing(
                gameTitle = "${game.whiteName} vs ${game.blackName}",
                currentPly = 0,
                totalPlies = game.moves.size,
                depth = depth,
                currentMoveSan = "Starting engine..."
            )

            val result = analyzerService.analyzeGame(
                game = game,
                depth = depth,
                thresholds = ClassificationThresholds()
            ) { ply, total, moveSan ->
                _analysisProgress.value = AnalysisProgressState.Analyzing(
                    gameTitle = "${game.whiteName} vs ${game.blackName}",
                    currentPly = ply,
                    totalPlies = total,
                    depth = depth,
                    currentMoveSan = moveSan
                )
            }

            result.fold(
                onSuccess = { payload ->
                    val savedId = repository.saveAnalyzedGame(
                        game = game,
                        payload = payload,
                        depthUsed = depth,
                        preset = preset
                    )
                    _analysisProgress.value = AnalysisProgressState.Completed(savedId)
                },
                onFailure = { err ->
                    _analysisProgress.value = AnalysisProgressState.Error(
                        err.message ?: "Engine analysis failed unexpectedly."
                    )
                }
            )
        }
    }

    fun cancelAnalysis() {
        analysisJob?.cancel()
        engineManager.stopCurrentSearch()
        _analysisProgress.value = AnalysisProgressState.Cancelled
    }

    fun resetAnalysisState() {
        _analysisProgress.value = AnalysisProgressState.Idle
    }

    fun dismissGamePicker() {
        _uiState.value = _uiState.value.copy(pendingGamesToPick = emptyList())
    }

    fun openPasteDialog() {
        _uiState.value = _uiState.value.copy(showPastePgnDialog = true)
    }

    fun dismissPasteDialog() {
        _uiState.value = _uiState.value.copy(showPastePgnDialog = false)
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}
