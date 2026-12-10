package com.example

import android.app.Application
import com.example.chess.coach.CoachTtsManager
import com.example.chess.engine.GameAnalyzerService
import com.example.chess.engine.StockfishEngineManager
import com.example.data.GameHistoryRepository
import com.example.data.SettingsDataStore
import com.example.data.db.AppDatabase

class ChessAnalyzerApp : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var historyRepository: GameHistoryRepository
        private set

    lateinit var settingsDataStore: SettingsDataStore
        private set

    lateinit var stockfishEngine: StockfishEngineManager
        private set

    lateinit var gameAnalyzerService: GameAnalyzerService
        private set

    lateinit var coachTtsManager: CoachTtsManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        historyRepository = GameHistoryRepository(database.analyzedGameDao())
        settingsDataStore = SettingsDataStore(this)
        stockfishEngine = StockfishEngineManager()
        gameAnalyzerService = GameAnalyzerService(stockfishEngine)
        coachTtsManager = CoachTtsManager(this)
    }

    override fun onTerminate() {
        super.onTerminate()
        coachTtsManager.shutdown()
    }
}
