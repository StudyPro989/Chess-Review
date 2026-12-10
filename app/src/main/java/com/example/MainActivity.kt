package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.screens.AdvancedAnalysisScreen
import com.example.ui.screens.GameReviewScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ChessAnalyzerTheme
import com.example.ui.viewmodel.AnalysisViewModel
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ReviewViewModel
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class ReviewRoute(val gameId: Long)

@Serializable
data class AnalysisRoute(val gameId: Long? = null, val initialFen: String? = null)

@Serializable
data object HistoryRoute

@Serializable
data object SettingsRoute

private data class TopTabItem(
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = application as ChessAnalyzerApp
            val settings by app.settingsDataStore.settingsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.UserSettings()
            )

            ChessAnalyzerTheme(darkTheme = settings.darkMode) {
                ChessAnalyzerRoot()
            }
        }
    }
}

@Composable
fun ChessAnalyzerRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val isReviewScreen = currentDestination?.hasRoute<ReviewRoute>() == true

    val topTabs = listOf(
        TopTabItem("Home", HomeRoute, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        TopTabItem("Analysis", AnalysisRoute(), Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_analysis"),
        TopTabItem("History", HistoryRoute, Icons.Filled.History, Icons.Outlined.History, "nav_history"),
        TopTabItem("Settings", SettingsRoute, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    fun isTabSelected(tab: TopTabItem): Boolean = when (tab.route) {
        is HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
        is AnalysisRoute -> currentDestination?.hasRoute<AnalysisRoute>() == true
        is HistoryRoute -> currentDestination?.hasRoute<HistoryRoute>() == true
        is SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
        else -> false
    }

    fun navigateToTab(tab: TopTabItem) {
        navController.navigate(tab.route) {
            popUpTo(HomeRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp && !isReviewScreen

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !isReviewScreen) {
                    NavigationBar {
                        topTabs.forEach { tab ->
                            val selected = isTabSelected(tab)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        topTabs.forEach { tab ->
                            val selected = isTabSelected(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<HomeRoute> {
                        val mainVm: MainViewModel = viewModel()
                        HomeScreen(
                            viewModel = mainVm,
                            onOpenReview = { gameId ->
                                navController.navigate(ReviewRoute(gameId))
                            },
                            onOpenFreeBoard = {
                                navController.navigate(AnalysisRoute())
                            },
                            onOpenHistory = {
                                navController.navigate(HistoryRoute)
                            }
                        )
                    }

                    composable<ReviewRoute> { entry ->
                        val route = entry.toRoute<ReviewRoute>()
                        val reviewVm: ReviewViewModel = viewModel()
                        GameReviewScreen(
                            gameId = route.gameId,
                            viewModel = reviewVm,
                            onBack = { navController.popBackStack() },
                            onOpenAdvancedAnalysis = { gId, fen ->
                                navController.navigate(AnalysisRoute(gameId = gId, initialFen = fen))
                            }
                        )
                    }

                    composable<AnalysisRoute> { entry ->
                        val route = entry.toRoute<AnalysisRoute>()
                        val analysisVm: AnalysisViewModel = viewModel()
                        AdvancedAnalysisScreen(
                            gameId = route.gameId,
                            initialFen = route.initialFen,
                            viewModel = analysisVm,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<HistoryRoute> {
                        val historyVm: HistoryViewModel = viewModel()
                        HistoryScreen(
                            viewModel = historyVm,
                            onOpenReview = { gameId ->
                                navController.navigate(ReviewRoute(gameId))
                            }
                        )
                    }

                    composable<SettingsRoute> {
                        val settingsVm: SettingsViewModel = viewModel()
                        SettingsScreen(viewModel = settingsVm)
                    }
                }
            }
        }
    }
}
