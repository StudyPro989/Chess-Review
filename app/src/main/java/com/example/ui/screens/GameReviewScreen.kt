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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.example.chess.model.AnalyzedGameDetail
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.MoveClassification
import com.example.chess.model.SideBreakdown
import com.example.chess.pgn.ChessBoardHelper
import com.example.ui.components.AnimeCoachCharacter
import com.example.ui.components.BoardArrow
import com.example.ui.components.ClassificationBadge
import com.example.ui.components.EvaluationBar
import com.example.ui.components.GlassCard
import com.example.ui.components.InteractiveChessboard
import com.example.ui.components.classificationColor
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.LocalChessColors
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.ReviewUiState
import com.example.ui.viewmodel.ReviewViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameReviewScreen(
    gameId: Long,
    viewModel: ReviewViewModel,
    onBack: () -> Unit,
    onOpenAdvancedAnalysis: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(gameId) {
        viewModel.loadGame(gameId)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.ttsManager.isSpeaking.collectAsStateWithLifecycle()
    val isPaused by viewModel.ttsManager.isPaused.collectAsStateWithLifecycle()
    val mouthOpen by viewModel.ttsManager.mouthOpenness.collectAsStateWithLifecycle()

    if (uiState.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NeonCyan)
        }
        return
    }

    val game = uiState.game
    if (game == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Game not found in local history.", style = MaterialTheme.typography.titleMedium)
                Button(onClick = onBack) { Text("Back to Home") }
            }
        }
        return
    }

    val boardUiState = viewModel.boardUiState()
    val currentMove = uiState.currentMove
    val lastMoveSquares = uiState.exploreLastMove
        ?: currentMove?.let { ChessBoardHelper.parseUciSquares(it.uci) }
    val arrows = if (uiState.showBestMoveArrow && currentMove != null && uiState.exploreFen == null) {
        ChessBoardHelper.parseUciSquares(currentMove.bestMoveUci)?.let { (f, t) ->
            listOf(BoardArrow(f, t, NeonCyan))
        } ?: emptyList()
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
        // Top Header Bar
        ReviewTopHeader(
            game = game,
            onBack = onBack,
            onFlip = { viewModel.toggleFlip() },
            onToggleArrows = { viewModel.toggleBestMoveArrow() },
            showArrows = uiState.showBestMoveArrow,
            onOpenDeepAnalysis = { onOpenAdvancedAnalysis(game.id, uiState.displayedFen) }
        )

        // Adaptive Center Content: 3-column on Landscape / Tablet, Stacked on Portrait
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            val isWide = maxWidth >= 680.dp

            if (isWide) {
                // 3-COLUMN LANDSCAPE / TABLET LAYOUT: LEFT (Board + Eval), CENTER (Moves + Eval), RIGHT (Coach + Voice)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // LEFT SECTION
                    Row(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EvaluationBar(
                            score = uiState.displayedScore,
                            isFlipped = uiState.isFlipped,
                            modifier = Modifier.fillMaxHeight(0.92f)
                        )
                        InteractiveChessboard(
                            boardState = boardUiState,
                            isFlipped = uiState.isFlipped,
                            boardTheme = settings.boardTheme,
                            pieceTheme = settings.pieceTheme,
                            lastMoveSquares = lastMoveSquares,
                            arrows = arrows,
                            interactive = true,
                            onMoveAttempt = { from, to, promo ->
                                viewModel.tryBoardMove(from, to, promo)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // CENTER SECTION
                    CenterMoveAnalysisPanel(
                        game = game,
                        uiState = uiState,
                        onSelectPly = { viewModel.goToPly(it) },
                        onResetExplore = { viewModel.resetExploration() },
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                    )

                    // RIGHT SECTION: 2D Animated Anime Coach + Speech Bubble + Voice Controls
                    RightCoachPanel(
                        uiState = uiState,
                        isSpeaking = isSpeaking,
                        isPaused = isPaused,
                        mouthOpenness = mouthOpen,
                        onSpeakOrPause = { viewModel.pauseOrResumeSpeech() },
                        onStop = { viewModel.stopSpeech() },
                        onReplay = { viewModel.replaySpeech() },
                        onToggleAutoReview = { viewModel.toggleAutoReview() },
                        modifier = Modifier
                            .weight(1.0f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // PORTRAIT STACKED LAYOUT
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EvaluationBar(
                                score = uiState.displayedScore,
                                isFlipped = uiState.isFlipped,
                                modifier = Modifier.height(280.dp)
                            )
                            InteractiveChessboard(
                                boardState = boardUiState,
                                isFlipped = uiState.isFlipped,
                                boardTheme = settings.boardTheme,
                                pieceTheme = settings.pieceTheme,
                                lastMoveSquares = lastMoveSquares,
                                arrows = arrows,
                                interactive = true,
                                onMoveAttempt = { from, to, promo ->
                                    viewModel.tryBoardMove(from, to, promo)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Compact Right-Side Coach & Speech Card in Portrait
                    item {
                        PortraitCoachCard(
                            uiState = uiState,
                            isSpeaking = isSpeaking,
                            isPaused = isPaused,
                            mouthOpenness = mouthOpen,
                            onSpeakOrPause = { viewModel.pauseOrResumeSpeech() },
                            onStop = { viewModel.stopSpeech() },
                            onReplay = { viewModel.replaySpeech() },
                            onToggleAutoReview = { viewModel.toggleAutoReview() }
                        )
                    }

                    // Move List & Classification Details
                    item {
                        CenterMoveAnalysisPanel(
                            game = game,
                            uiState = uiState,
                            onSelectPly = { viewModel.goToPly(it) },
                            onResetExplore = { viewModel.resetExploration() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        )
                    }
                }
            }
        }

        // BOTTOM SECTION: Timeline, Navigation Controls, Game Summary Trigger
        BottomPlaybackBar(
            uiState = uiState,
            totalPlies = game.payload.moves.size,
            onFirst = { viewModel.firstMove() },
            onPrev = { viewModel.prevMove() },
            onNext = { viewModel.nextMove() },
            onLast = { viewModel.lastMove() },
            onToggleAutoplay = { viewModel.toggleAutoplay() },
            onScrubPly = { viewModel.goToPly(it, speakIfAuto = false) },
            onOpenSummary = { viewModel.toggleSummarySheet(true) }
        )
    }

    if (uiState.showSummarySheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleSummarySheet(false) }
        ) {
            GameSummarySheetContent(
                game = game,
                onOpenAdvancedAnalysis = {
                    viewModel.toggleSummarySheet(false)
                    onOpenAdvancedAnalysis(game.id, uiState.displayedFen)
                }
            )
        }
    }
}

@Composable
private fun ReviewTopHeader(
    game: AnalyzedGameDetail,
    onBack: () -> Unit,
    onFlip: () -> Unit,
    onToggleArrows: () -> Unit,
    showArrows: Boolean,
    onOpenDeepAnalysis: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${game.whiteName} vs ${game.blackName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${game.payload.opening} · W ${game.payload.summary.white.accuracy}% | B ${game.payload.summary.black.accuracy}%",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilterChip(
            selected = showArrows,
            onClick = onToggleArrows,
            label = { Text("Best") },
            modifier = Modifier.padding(end = 4.dp)
        )
        IconButton(
            onClick = onFlip,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("flip_board_button")
        ) {
            Icon(Icons.Filled.ScreenRotation, contentDescription = "Flip Board")
        }
        IconButton(
            onClick = onOpenDeepAnalysis,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("open_deep_analysis_button")
        ) {
            Icon(Icons.Filled.Psychology, contentDescription = "Advanced Analysis", tint = ElectricPurple)
        }
    }
}

@Composable
private fun CenterMoveAnalysisPanel(
    game: AnalyzedGameDetail,
    uiState: ReviewUiState,
    onSelectPly: (Int) -> Unit,
    onResetExplore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moves = game.payload.moves
    val currentMove = uiState.currentMove
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.currentPly) {
        val rowIndex = ((uiState.currentPly - 1).coerceAtLeast(0)) / 2
        if (rowIndex >= 0) {
            listState.animateScrollToItem(rowIndex)
        }
    }

    GlassCard(
        borderColor = LocalChessColors.current.glassBorder,
        cornerRadius = 16.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Current Move Eval + Best Move Header
            if (uiState.exploreFen != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Exploring Variation",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricPurple,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onResetExplore) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            } else if (currentMove != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${currentMove.moveNumber}.${if (currentMove.isWhite) "" else ".."} ${currentMove.san}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        ClassificationBadge(classification = currentMove.classification)
                    }
                    Text(
                        text = "Eval ${currentMove.scoreAfter.formatDisplay()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan
                    )
                }
                Text(
                    text = "Best: ${currentMove.bestMoveSan} · Depth ${game.depthUsed}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Starting Position · ${game.payload.opening}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Paired White / Black Move List
            val pairs = moves.chunked(2)
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(pairs) { pairIdx, pair ->
                    val whiteMove = pair.getOrNull(0)
                    val blackMove = pair.getOrNull(1)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${pairIdx + 1}.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(30.dp)
                        )
                        if (whiteMove != null) {
                            MoveChipItem(
                                move = whiteMove,
                                selected = uiState.currentPly == whiteMove.ply && uiState.exploreFen == null,
                                onClick = { onSelectPly(whiteMove.ply) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (blackMove != null) {
                            MoveChipItem(
                                move = blackMove,
                                selected = uiState.currentPly == blackMove.ply && uiState.exploreFen == null,
                                onClick = { onSelectPly(blackMove.ply) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveChipItem(
    move: AnalyzedMove,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeColor = classificationColor(move.classification)
    Surface(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("move_item_${move.ply}"),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) badgeColor.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = if (selected) BorderStroke(1.dp, badgeColor) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = move.san,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
            Text(
                text = move.classification.symbol,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun RightCoachPanel(
    uiState: ReviewUiState,
    isSpeaking: Boolean,
    isPaused: Boolean,
    mouthOpenness: Float,
    onSpeakOrPause: () -> Unit,
    onStop: () -> Unit,
    onReplay: () -> Unit,
    onToggleAutoReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        borderColor = LocalChessColors.current.glassBorderSecondary,
        cornerRadius = 16.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated 2D Anime Coach
            AnimeCoachCharacter(
                expression = uiState.coachExpression,
                isSpeaking = isSpeaking,
                mouthOpenness = mouthOpenness,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.54f)
                    .testTag("anime_coach_avatar")
            )

            // Speech Bubble
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.46f)
            ) {
                LazyColumn(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Text(
                            text = "Coach Analysis · ${uiState.coachExpression.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    item {
                        Text(
                            text = uiState.coachSpeechText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("coach_speech_bubble")
                        )
                    }
                    uiState.currentMove?.comment?.let { pgnComment ->
                        item {
                            Text(
                                text = "PGN Note: $pgnComment",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            CoachVoiceControlRow(
                isSpeaking = isSpeaking,
                isPaused = isPaused,
                isAutoReview = uiState.isAutoReview,
                onSpeakOrPause = onSpeakOrPause,
                onStop = onStop,
                onReplay = onReplay,
                onToggleAutoReview = onToggleAutoReview
            )
        }
    }
}

@Composable
private fun PortraitCoachCard(
    uiState: ReviewUiState,
    isSpeaking: Boolean,
    isPaused: Boolean,
    mouthOpenness: Float,
    onSpeakOrPause: () -> Unit,
    onStop: () -> Unit,
    onReplay: () -> Unit,
    onToggleAutoReview: () -> Unit
) {
    GlassCard(
        borderColor = LocalChessColors.current.glassBorderSecondary,
        cornerRadius = 16.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimeCoachCharacter(
                    expression = uiState.coachExpression,
                    isSpeaking = isSpeaking,
                    mouthOpenness = mouthOpenness,
                    modifier = Modifier
                        .size(width = 96.dp, height = 112.dp)
                        .testTag("anime_coach_avatar")
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Grandmaster Coach",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = uiState.coachSpeechText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("coach_speech_bubble")
                        )
                    }
                }
            }
            CoachVoiceControlRow(
                isSpeaking = isSpeaking,
                isPaused = isPaused,
                isAutoReview = uiState.isAutoReview,
                onSpeakOrPause = onSpeakOrPause,
                onStop = onStop,
                onReplay = onReplay,
                onToggleAutoReview = onToggleAutoReview
            )
        }
    }
}

@Composable
private fun CoachVoiceControlRow(
    isSpeaking: Boolean,
    isPaused: Boolean,
    isAutoReview: Boolean,
    onSpeakOrPause: () -> Unit,
    onStop: () -> Unit,
    onReplay: () -> Unit,
    onToggleAutoReview: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onSpeakOrPause,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("coach_play_pause_button")
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Filled.Pause else Icons.Filled.VolumeUp,
                    contentDescription = if (isSpeaking) "Pause Coach" else if (isPaused) "Resume Coach" else "Speak",
                    tint = NeonCyan
                )
            }
            IconButton(
                onClick = onStop,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("coach_stop_button")
            ) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop Voice")
            }
            IconButton(
                onClick = onReplay,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("coach_replay_button")
            ) {
                Icon(Icons.Filled.Replay, contentDescription = "Replay Explanation")
            }
        }

        FilterChip(
            selected = isAutoReview,
            onClick = onToggleAutoReview,
            leadingIcon = {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = { Text(if (isAutoReview) "Auto-Review On" else "Auto Review") },
            modifier = Modifier.testTag("auto_review_toggle")
        )
    }
}

@Composable
private fun BottomPlaybackBar(
    uiState: ReviewUiState,
    totalPlies: Int,
    onFirst: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onLast: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onScrubPly: (Int) -> Unit,
    onOpenSummary: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            if (totalPlies > 0) {
                Slider(
                    value = uiState.currentPly.toFloat(),
                    onValueChange = { onScrubPly(it.toInt()) },
                    valueRange = 0f..totalPlies.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .testTag("move_timeline_slider")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onFirst, modifier = Modifier.minimumInteractiveComponentSize().testTag("first_move_btn")) {
                        Icon(Icons.Filled.FirstPage, contentDescription = "First Move")
                    }
                    IconButton(onClick = onPrev, modifier = Modifier.minimumInteractiveComponentSize().testTag("prev_move_btn")) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Move")
                    }
                    IconButton(onClick = onToggleAutoplay, modifier = Modifier.minimumInteractiveComponentSize().testTag("autoplay_btn")) {
                        Icon(
                            if (uiState.isAutoplay) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (uiState.isAutoplay) "Pause" else "Autoplay",
                            tint = NeonCyan
                        )
                    }
                    IconButton(onClick = onNext, modifier = Modifier.minimumInteractiveComponentSize().testTag("next_move_btn")) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Move")
                    }
                    IconButton(onClick = onLast, modifier = Modifier.minimumInteractiveComponentSize().testTag("last_move_btn")) {
                        Icon(Icons.Filled.LastPage, contentDescription = "Last Move")
                    }
                }

                OutlinedButton(
                    onClick = onOpenSummary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_summary_button")
                ) {
                    Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Summary", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun GameSummarySheetContent(
    game: AnalyzedGameDetail,
    onOpenAdvancedAnalysis: () -> Unit
) {
    val summary = game.payload.summary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Game Summary · ${game.result}",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${game.whiteName} vs ${game.blackName} · ${summary.totalMoves} moves · ${game.payload.opening}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Accuracy Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                borderColor = NeonCyan.copy(alpha = 0.55f),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(game.whiteName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${summary.white.accuracy}%", style = MaterialTheme.typography.headlineMedium, color = NeonCyan, fontWeight = FontWeight.Bold)
                    Text("White Accuracy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            GlassCard(
                borderColor = ElectricPurple.copy(alpha = 0.55f),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(game.blackName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${summary.black.accuracy}%", style = MaterialTheme.typography.headlineMedium, color = ElectricPurple, fontWeight = FontWeight.Bold)
                    Text("Black Accuracy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Breakdown Table
        SummaryClassificationTable(white = summary.white, black = summary.black)

        // Natural-Language Engine Summary
        GlassCard(borderColor = LocalChessColors.current.glassBorder) {
            Text(
                text = summary.naturalSummary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(14.dp)
            )
        }

        Button(
            onClick = onOpenAdvancedAnalysis,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
        ) {
            Icon(Icons.Filled.Psychology, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Explore in Advanced Analysis")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SummaryClassificationTable(white: SideBreakdown, black: SideBreakdown) {
    val rows = listOf(
        Triple(MoveClassification.BRILLIANT, white.brilliant, black.brilliant),
        Triple(MoveClassification.GREAT, white.great, black.great),
        Triple(MoveClassification.BEST, white.best, black.best),
        Triple(MoveClassification.INACCURACY, white.inaccuracy, black.inaccuracy),
        Triple(MoveClassification.MISTAKE, white.mistake, black.mistake),
        Triple(MoveClassification.BLUNDER, white.blunder, black.blunder),
        Triple(MoveClassification.MISSED_WIN, white.missedWin, black.missedWin)
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEach { (cls, wCount, bCount) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = wCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(36.dp),
                    fontWeight = FontWeight.Bold
                )
                ClassificationBadge(classification = cls)
                Text(
                    text = bCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(36.dp),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
