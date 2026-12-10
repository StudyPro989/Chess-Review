package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.chess.model.AnalysisPreset
import com.example.chess.model.BoardTheme
import com.example.chess.model.PieceTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "chess_analyzer_settings")

data class UserSettings(
    val darkMode: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.CYBER_NAVY,
    val pieceTheme: PieceTheme = PieceTheme.NEO_VECTOR,
    val analysisPreset: AnalysisPreset = AnalysisPreset.BALANCED,
    val engineDepth: Int = AnalysisPreset.BALANCED.defaultDepth,
    val coachVoiceName: String = "",
    val coachSpeed: Float = 1.0f,
    val autoNarration: Boolean = true
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val BOARD_THEME = stringPreferencesKey("board_theme")
        val PIECE_THEME = stringPreferencesKey("piece_theme")
        val ANALYSIS_PRESET = stringPreferencesKey("analysis_preset")
        val ENGINE_DEPTH = intPreferencesKey("engine_depth")
        val COACH_VOICE = stringPreferencesKey("coach_voice")
        val COACH_SPEED = floatPreferencesKey("coach_speed")
        val AUTO_NARRATION = booleanPreferencesKey("auto_narration")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        val presetName = prefs[Keys.ANALYSIS_PRESET] ?: AnalysisPreset.BALANCED.name
        val preset = runCatching { AnalysisPreset.valueOf(presetName) }.getOrDefault(AnalysisPreset.BALANCED)

        val boardThemeName = prefs[Keys.BOARD_THEME] ?: BoardTheme.CYBER_NAVY.name
        val boardTheme = runCatching { BoardTheme.valueOf(boardThemeName) }.getOrDefault(BoardTheme.CYBER_NAVY)

        val pieceThemeName = prefs[Keys.PIECE_THEME] ?: PieceTheme.NEO_VECTOR.name
        val pieceTheme = runCatching { PieceTheme.valueOf(pieceThemeName) }.getOrDefault(PieceTheme.NEO_VECTOR)

        UserSettings(
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            boardTheme = boardTheme,
            pieceTheme = pieceTheme,
            analysisPreset = preset,
            engineDepth = (prefs[Keys.ENGINE_DEPTH] ?: preset.defaultDepth).coerceIn(6, 20),
            coachVoiceName = prefs[Keys.COACH_VOICE] ?: "",
            coachSpeed = (prefs[Keys.COACH_SPEED] ?: 1.0f).coerceIn(0.6f, 1.8f),
            autoNarration = prefs[Keys.AUTO_NARRATION] ?: true
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setBoardTheme(theme: BoardTheme) {
        context.settingsDataStore.edit { it[Keys.BOARD_THEME] = theme.name }
    }

    suspend fun setPieceTheme(theme: PieceTheme) {
        context.settingsDataStore.edit { it[Keys.PIECE_THEME] = theme.name }
    }

    suspend fun setAnalysisPreset(preset: AnalysisPreset) {
        context.settingsDataStore.edit {
            it[Keys.ANALYSIS_PRESET] = preset.name
            it[Keys.ENGINE_DEPTH] = preset.defaultDepth
        }
    }

    suspend fun setEngineDepth(depth: Int) {
        context.settingsDataStore.edit { it[Keys.ENGINE_DEPTH] = depth.coerceIn(6, 20) }
    }

    suspend fun setCoachVoiceName(voiceName: String) {
        context.settingsDataStore.edit { it[Keys.COACH_VOICE] = voiceName }
    }

    suspend fun setCoachSpeed(speed: Float) {
        context.settingsDataStore.edit { it[Keys.COACH_SPEED] = speed.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setAutoNarration(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_NARRATION] = enabled }
    }
}
