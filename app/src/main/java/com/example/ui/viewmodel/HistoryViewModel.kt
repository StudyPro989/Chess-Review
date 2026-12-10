package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ChessAnalyzerApp
import com.example.data.db.AnalyzedGameEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HistorySortOrder {
    NEWEST_FIRST,
    OLDEST_FIRST
}

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ChessAnalyzerApp
    private val repository = app.historyRepository

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(HistorySortOrder.NEWEST_FIRST)
    val sortOrder: StateFlow<HistorySortOrder> = _sortOrder.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val filteredGames: StateFlow<List<AnalyzedGameEntity>> = combine(
        repository.gamesNewestFirst,
        _searchQuery,
        _sortOrder
    ) { games, query, sort ->
        val trimmed = query.trim().lowercase()
        val matched = if (trimmed.isEmpty()) {
            games
        } else {
            games.filter {
                it.whiteName.lowercase().contains(trimmed) ||
                    it.blackName.lowercase().contains(trimmed) ||
                    it.event.lowercase().contains(trimmed) ||
                    it.opening.lowercase().contains(trimmed) ||
                    it.date.lowercase().contains(trimmed)
            }
        }
        when (sort) {
            HistorySortOrder.NEWEST_FIRST -> matched.sortedByDescending { it.analyzedAtMillis }
            HistorySortOrder.OLDEST_FIRST -> matched.sortedBy { it.analyzedAtMillis }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleSortOrder() {
        _sortOrder.value = if (_sortOrder.value == HistorySortOrder.NEWEST_FIRST) {
            HistorySortOrder.OLDEST_FIRST
        } else {
            HistorySortOrder.NEWEST_FIRST
        }
    }

    fun deleteGame(id: Long) {
        viewModelScope.launch {
            repository.deleteGame(id)
            _statusMessage.value = "Game deleted from history."
        }
    }

    fun exportPgnToUri(gameId: Long, uri: Uri) {
        viewModelScope.launch {
            val detail = repository.getGameDetail(gameId) ?: return@launch
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(detail.originalPgn)
                    }
                }.isSuccess
            }
            _statusMessage.value = if (success) "PGN exported successfully." else "Failed to export PGN."
        }
    }

    fun exportJsonToUri(gameId: Long, uri: Uri) {
        viewModelScope.launch {
            val detail = repository.getGameDetail(gameId) ?: return@launch
            val jsonText = repository.exportAnalysisJson(detail)
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(jsonText)
                    }
                }.isSuccess
            }
            _statusMessage.value = if (success) "Analysis JSON exported successfully." else "Failed to export JSON."
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
