package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.chess.model.AnalysisPreset
import com.example.chess.model.AnalysisProgressState
import com.example.chess.model.ParsedPgnGame
import com.example.data.db.AnalyzedGameEntity
import com.example.ui.components.GlassCard
import com.example.ui.theme.ClassBest
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.LocalChessColors
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.MainViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenReview: (Long) -> Unit,
    onOpenFreeBoard: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val progress by viewModel.analysisProgress.collectAsStateWithLifecycle()

    LaunchedEffect(progress) {
        val completed = progress as? AnalysisProgressState.Completed
        if (completed != null) {
            viewModel.resetAnalysisState()
            onOpenReview(completed.gameId)
        }
    }

    val pgnPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onPgnUriSelected(uri)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Welcome Card
            item {
                GlassCard(
                    borderColor = LocalChessColors.current.glassBorder,
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.chess_knight_icon_1796890094801),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Personal AI Chess Coach & Stockfish Review",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NeonCyan
                                )
                            }
                        }

                        Text(
                            text = "Import any PGN game to uncover brilliant tactics, blunders, accuracy scores, and spoken grandmaster coaching.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    pgnPickerLauncher.launch(
                                        arrayOf(
                                            "application/x-chess-pgn",
                                            "application/vnd.chess-pgn",
                                            "text/plain",
                                            "*/*"
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("upload_pgn_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FileUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.upload_pgn), maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = { viewModel.openPasteDialog() },
                                border = BorderStroke(1.dp, LocalChessColors.current.glassBorderSecondary),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("paste_pgn_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.paste_pgn), maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Performance Statistics Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMetricCard(
                        icon = Icons.Filled.Analytics,
                        label = stringResource(R.string.total_games_analyzed),
                        value = metrics.totalGames.toString(),
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        icon = Icons.Filled.QueryStats,
                        label = stringResource(R.string.average_accuracy),
                        value = if (metrics.totalGames == 0) "—" else "${metrics.averageAccuracy}%",
                        accent = ElectricPurple,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        icon = Icons.Filled.EmojiEvents,
                        label = stringResource(R.string.best_accuracy),
                        value = if (metrics.totalGames == 0) "—" else "${metrics.bestAccuracy}%",
                        accent = ClassBest,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Quick Analysis Board shortcut
            item {
                GlassCard(
                    borderColor = LocalChessColors.current.glassBorderSecondary,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenFreeBoard() }
                        .testTag("open_analysis_board_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ElectricPurple.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Psychology,
                                contentDescription = null,
                                tint = ElectricPurple
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Free Analysis Board",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Explore lines, multi-PV continuations, and live Stockfish eval",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open Analysis Board",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Recent Games Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.recent_games),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (metrics.recentGames.isNotEmpty()) {
                        TextButton(onClick = onOpenHistory) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("View All")
                        }
                    }
                }
            }

            if (metrics.recentGames.isEmpty()) {
                item {
                    GlassCard(
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        cornerRadius = 18.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = stringResource(R.string.empty_dashboard_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.empty_dashboard_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(metrics.recentGames, key = { it.id }) { game ->
                    RecentGameCard(
                        game = game,
                        onClick = { onOpenReview(game.id) }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }

        // Live Stockfish Analysis Progress Overlay
        AnimatedVisibility(
            visible = progress is AnalysisProgressState.Parsing || progress is AnalysisProgressState.Analyzing,
            modifier = Modifier.align(Alignment.Center)
        ) {
            AnalysisProgressDialog(
                progress = progress,
                onCancel = { viewModel.cancelAnalysis() }
            )
        }
    }

    // Multi-game PGN & Depth Preset Picker Sheet
    if (uiState.pendingGamesToPick.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissGamePicker() }
        ) {
            GameAndPresetPickerSheet(
                games = uiState.pendingGamesToPick,
                selectedPreset = uiState.selectedPreset,
                customDepth = uiState.customDepth,
                onSelectPreset = { viewModel.selectPreset(it) },
                onDepthChange = { viewModel.updateCustomDepth(it) },
                onAnalyzeGame = { viewModel.startAnalyzingGame(it) },
                onDismiss = { viewModel.dismissGamePicker() }
            )
        }
    }

    // Paste PGN Dialog
    if (uiState.showPastePgnDialog) {
        PastePgnDialog(
            onSubmit = { viewModel.onPgnTextSubmitted(it) },
            onDismiss = { viewModel.dismissPasteDialog() }
        )
    }

    // Error Alert
    val activeError = uiState.errorMessage ?: (progress as? AnalysisProgressState.Error)?.message
    if (activeError != null) {
        AlertDialog(
            onDismissRequest = {
                viewModel.dismissError()
                viewModel.resetAnalysisState()
            },
            title = { Text("PGN / Analysis Notice") },
            text = { Text(activeError) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissError()
                        viewModel.resetAnalysisState()
                    }
                ) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun StatMetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    GlassCard(
        borderColor = accent.copy(alpha = 0.35f),
        cornerRadius = 16.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentGameCard(
    game: AnalyzedGameEntity,
    onClick: () -> Unit
) {
    GlassCard(
        borderColor = LocalChessColors.current.glassBorder,
        cornerRadius = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("recent_game_card_${game.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${game.whiteName} vs ${game.blackName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${game.opening} · ${game.result} · ${game.totalMoves} moves",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${game.event} · ${game.date}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NeonCyan.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "W ${game.whiteAccuracy}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ElectricPurple.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "B ${game.blackAccuracy}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricPurple,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GameAndPresetPickerSheet(
    games: List<ParsedPgnGame>,
    selectedPreset: AnalysisPreset,
    customDepth: Int,
    onSelectPreset: (AnalysisPreset) -> Unit,
    onDepthChange: (Int) -> Unit,
    onAnalyzeGame: (ParsedPgnGame) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (games.size == 1) "Ready to Analyze" else "Select a Game (${games.size} found)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Choose Stockfish speed & depth preset",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Close picker")
            }
        }

        // All 3 Stockfish Presets selectable by user
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnalysisPreset.entries.forEach { preset ->
                FilterChip(
                    selected = selectedPreset == preset,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.displayName, maxLines = 1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preset_chip_${preset.name.lowercase()}")
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Filled.Tune, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
            Text(
                text = "Depth $customDepth",
                style = MaterialTheme.typography.labelMedium,
                color = NeonCyan
            )
            Slider(
                value = customDepth.toFloat(),
                onValueChange = { onDepthChange(it.roundToInt()) },
                valueRange = 6f..18f,
                steps = 11,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height((games.size * 86).coerceIn(96, 300).dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(games, key = { it.indexInFile }) { game ->
                GlassCard(
                    borderColor = LocalChessColors.current.glassBorder,
                    cornerRadius = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${game.whiteName} vs ${game.blackName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${game.event} · ${game.result} · ${game.moves.size} plies",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onAnalyzeGame(game) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("analyze_game_button_${game.indexInFile}")
                        ) {
                            Text("Analyze")
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PastePgnDialog(
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste PGN Text") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("[Event \"...\"]\n1. e4 e5 2. Nf3 Nc6 ...") },
                minLines = 6,
                maxLines = 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("paste_pgn_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("submit_pasted_pgn")
            ) {
                Text("Parse PGN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AnalysisProgressDialog(
    progress: AnalysisProgressState,
    onCancel: () -> Unit
) {
    GlassCard(
        borderColor = NeonCyan.copy(alpha = 0.7f),
        cornerRadius = 20.dp,
        modifier = Modifier
            .padding(24.dp)
            .widthIn(max = 360.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (progress is AnalysisProgressState.Parsing) {
                    "Validating PGN..."
                } else {
                    "Stockfish Engine Analyzing"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (progress is AnalysisProgressState.Analyzing) {
                Text(
                    text = progress.gameTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "Move ${progress.currentPly} / ${progress.totalPlies} (${progress.currentMoveSan}) · Depth ${progress.depth}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_analysis_button")
                ) {
                    Text("Cancel")
                }
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
