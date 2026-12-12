package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chess.pgn.ChessBoardHelper
import com.example.ui.components.BoardArrow
import com.example.ui.components.EvaluationBar
import com.example.ui.components.EvaluationGraph
import com.example.ui.components.GlassCard
import com.example.ui.components.InteractiveChessboard
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.LocalChessColors
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.AnalysisViewModel
import kotlin.math.roundToInt

@Composable
fun AdvancedAnalysisScreen(
    gameId: Long?,
    initialFen: String?,
    viewModel: AnalysisViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(gameId, initialFen) {
        viewModel.initAnalysis(gameId, initialFen)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val boardUiState = viewModel.boardUiState()

    val moveBadge = if (uiState.variationStack.isEmpty() && uiState.basePly > 0) {
        val currentMove = uiState.game?.payload?.moves?.getOrNull(uiState.basePly - 1)
        val destSquare = uiState.lastMoveSquares?.second
        if (currentMove != null && destSquare != null) {
            destSquare to currentMove.classification
        } else null
    } else null

    val arrows = if (uiState.showArrows) {
        uiState.liveLines.mapIndexedNotNull { index, line ->
            val uci = line.pvUci.firstOrNull() ?: return@mapIndexedNotNull null
            val squares = ChessBoardHelper.parseUciSquares(uci) ?: return@mapIndexedNotNull null
            BoardArrow(
                from = squares.first,
                to = squares.second,
                color = if (index == 0) NeonCyan else ElectricPurple.copy(alpha = 0.72f)
            )
        }
    } else emptyList()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Advanced Analysis",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = uiState.game?.let { "${it.whiteName} vs ${it.blackName}" } ?: "Free Position Explorer",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilterChip(
                selected = uiState.showArrows,
                onClick = { viewModel.toggleArrows() },
                label = { Text("Arrows") }
            )
            IconButton(
                onClick = { viewModel.toggleFlip() },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.ScreenRotation, contentDescription = "Flip Board")
            }
        }

        if (uiState.isSearching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            val isWide = maxWidth >= 680.dp

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EvaluationBar(
                            score = uiState.activeScore,
                            isFlipped = uiState.isFlipped,
                            modifier = Modifier.height(320.dp)
                        )
                        InteractiveChessboard(
                            boardState = boardUiState,
                            isFlipped = uiState.isFlipped,
                            boardTheme = settings.boardTheme,
                            pieceTheme = settings.pieceTheme,
                            lastMoveSquares = uiState.lastMoveSquares,
                            moveBadge = moveBadge,
                            arrows = arrows,
                            interactive = true,
                            onMoveAttempt = { from, to, promo ->
                                viewModel.tryMakeVariationMove(from, to, promo)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AnalysisInspectorColumn(
                        uiState = uiState,
                        viewModel = viewModel,
                        modifier = Modifier.weight(1.05f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EvaluationBar(
                                score = uiState.activeScore,
                                isFlipped = uiState.isFlipped,
                                modifier = Modifier.height(270.dp)
                            )
                            InteractiveChessboard(
                                boardState = boardUiState,
                                isFlipped = uiState.isFlipped,
                                boardTheme = settings.boardTheme,
                                pieceTheme = settings.pieceTheme,
                                lastMoveSquares = uiState.lastMoveSquares,
                                moveBadge = moveBadge,
                                arrows = arrows,
                                interactive = true,
                                onMoveAttempt = { from, to, promo ->
                                    viewModel.tryMakeVariationMove(from, to, promo)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        AnalysisInspectorCards(uiState = uiState, viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalysisInspectorColumn(
    uiState: com.example.ui.viewmodel.AnalysisUiState,
    viewModel: AnalysisViewModel,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        item {
            AnalysisInspectorCards(uiState = uiState, viewModel = viewModel)
        }
    }
}

@Composable
private fun AnalysisInspectorCards(
    uiState: com.example.ui.viewmodel.AnalysisUiState,
    viewModel: AnalysisViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Temporary Variation Bar
        GlassCard(borderColor = LocalChessColors.current.glassBorderSecondary) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Explore, contentDescription = null, tint = ElectricPurple, modifier = Modifier.size(18.dp))
                        Text("Temporary Variation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row {
                        IconButton(
                            onClick = { viewModel.undoVariationMove() },
                            enabled = uiState.variationStack.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo Variation Move")
                        }
                        TextButton(
                            onClick = { viewModel.resetVariation() },
                            enabled = uiState.variationStack.isNotEmpty()
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }
                }
                val varText = if (uiState.variationStack.isEmpty()) {
                    "Play moves on the board or tap an engine line below to explore alternatives safely."
                } else {
                    uiState.variationStack.joinToString(" ") { it.san }
                }
                Text(
                    text = varText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Engine Controls (Depth & MultiPV Lines)
        GlassCard(borderColor = LocalChessColors.current.glassBorder) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Stockfish Lines (Depth ${uiState.engineDepth})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3).forEach { pvCount ->
                            FilterChip(
                                selected = uiState.multiPvCount == pvCount,
                                onClick = { viewModel.setMultiPv(pvCount) },
                                label = { Text("${pvCount}PV") }
                            )
                        }
                    }
                }

                Slider(
                    value = uiState.engineDepth.toFloat(),
                    onValueChange = { viewModel.setEngineDepth(it.roundToInt()) },
                    valueRange = 6f..18f,
                    steps = 11
                )

                if (uiState.errorMessage != null) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                uiState.liveLines.forEach { line ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(
                            1.dp,
                            if (line.multiPvIndex == 1) NeonCyan.copy(alpha = 0.5f) else ElectricPurple.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                line.pvUci.firstOrNull()?.let { viewModel.playEngineLineMove(it) }
                            }
                            .testTag("engine_line_${line.multiPvIndex}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = line.score.formatDisplay(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (line.multiPvIndex == 1) NeonCyan else ElectricPurple,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = line.pvSan.joinToString(" "),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "d${line.depth}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Evaluation Graph when reviewing a saved game
        uiState.game?.let { detail ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Game Evaluation Graph (tap to jump)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                EvaluationGraph(
                    moves = detail.payload.moves,
                    selectedPly = uiState.basePly,
                    onSelectPly = { viewModel.selectGamePly(it) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
