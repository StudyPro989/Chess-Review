package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ChessAnalyzerApp
import com.example.chess.coach.TtsVoiceOption
import com.example.chess.model.AnalysisPreset
import com.example.chess.model.BoardTheme
import com.example.chess.model.PieceTheme
import com.example.data.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ChessAnalyzerApp
    private val settingsStore = app.settingsDataStore
    private val repository = app.historyRepository
    private val ttsManager = app.coachTtsManager

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val availableVoices: StateFlow<List<TtsVoiceOption>> = ttsManager.availableVoices

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun setDarkMode(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setDarkMode(enabled)
    }

    fun setBoardTheme(theme: BoardTheme) = viewModelScope.launch {
        settingsStore.setBoardTheme(theme)
    }

    fun setPieceTheme(theme: PieceTheme) = viewModelScope.launch {
        settingsStore.setPieceTheme(theme)
    }

    fun setAnalysisPreset(preset: AnalysisPreset) = viewModelScope.launch {
        settingsStore.setAnalysisPreset(preset)
    }

    fun setEngineDepth(depth: Int) = viewModelScope.launch {
        settingsStore.setEngineDepth(depth)
    }

    fun setCoachVoice(voiceName: String) = viewModelScope.launch {
        settingsStore.setCoachVoiceName(voiceName)
        ttsManager.updateSettings(settings.value.coachSpeed, voiceName)
    }

    fun setCoachSpeed(speed: Float) = viewModelScope.launch {
        settingsStore.setCoachSpeed(speed)
        ttsManager.updateSettings(speed, settings.value.coachVoiceName)
    }

    fun setAutoNarration(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setAutoNarration(enabled)
    }

    fun testCoachVoice() {
        ttsManager.updateSettings(settings.value.coachSpeed, settings.value.coachVoiceName)
        ttsManager.speak("Greetings. I am your Chess Analyzer coach. Let us examine your position calmly and precisely.")
    }

    fun clearAllHistory() = viewModelScope.launch {
        repository.clearAll()
        _feedbackMessage.value = "All analyzed games have been cleared."
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
