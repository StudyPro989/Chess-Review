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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chess.model.AnalyzedGameDetail
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.MoveClassification
import com.example.chess.model.SideBreakdown
import com.example.chess.pgn.ChessBoardHelper
import com.example.ui.components.AnimeCoachCharacter
import com.example.ui.components.BoardArrow
import com.example.ui.components.ClassificationCircleIcon
import com.example.ui.components.EvaluationBar
import com.example.ui.components.EvaluationGraph
import com.example.ui.components.GlassCard
import com.example.ui.components.InteractiveChessboard
import com.example.ui.components.classificationColor
import com.example.ui.theme.ClassBest
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.EvalBlack
import com.example.ui.theme.EvalWhite
import com.example.ui.theme.LocalChessColors
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.ReviewTab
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
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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

    val moveBadge = when {
        uiState.isShowingBestMove -> uiState.exploreLastMove?.second?.let { it to MoveClassification.BEST }
        uiState.retrySolved -> uiState.exploreLastMove?.second?.let { it to MoveClassification.BEST }
        uiState.exploreFen == null && currentMove != null -> lastMoveSquares?.second?.let { it to currentMove.classification }
        else -> null
    }

    val arrows = if (uiState.showBestMoveArrow && currentMove != null && !uiState.isRetryMode) {
        val shouldDrawBest = uiState.isShowingBestMove ||
            (uiState.exploreFen == null && !currentMove.uci.equals(currentMove.bestMoveUci, ignoreCase = true))
        if (shouldDrawBest) {
            ChessBoardHelper.parseUciSquares(currentMove.bestMoveUci)?.let { (f, t) ->
                listOf(BoardArrow(f, t, ClassBest))
            } ?: emptyList()
        } else emptyList()
    } else emptyList()

    val material = remember(boardUiState.fen) {
        ChessBoardHelper.computeMaterialAdvantage(boardUiState.fen)
    }

    val topIsWhite = uiState.isFlipped
    val topName = if (topIsWhite) game.whiteName else game.blackName
    val topAcc = if (topIsWhite) game.payload.summary.white.accuracy else game.payload.summary.black.accuracy
    val topAdv = if (topIsWhite) material.whiteAdvantage else material.blackAdvantage
    val topTurn = (boardUiState.sideToMove == com.github.bhlangonijr.chesslib.Side.WHITE) == topIsWhite

    val bottomIsWhite = !uiState.isFlipped
    val bottomName = if (bottomIsWhite) game.whiteName else game.blackName
    val bottomAcc = if (bottomIsWhite) game.payload.summary.white.accuracy else game.payload.summary.black.accuracy
    val bottomAdv = if (bottomIsWhite) material.whiteAdvantage else material.blackAdvantage
    val bottomTurn = (boardUiState.sideToMove == com.github.bhlangonijr.chesslib.Side.WHITE) == bottomIsWhite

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
        ReviewTopHeader(
            game = game,
            onBack = onBack,
            onFlip = { viewModel.toggleFlip() },
            onToggleArrows = { viewModel.toggleBestMoveArrow() },
            showArrows = uiState.showBestMoveArrow,
            onOpenDeepAnalysis = { onOpenAdvancedAnalysis(game.id, uiState.displayedFen) }
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
        ) {
            val isWide = maxWidth >= 680.dp
            val compactHeight = maxHeight < 560.dp

            if (isWide) {
                // 3-COLUMN LANDSCAPE / TABLET LAYOUT: LEFT (Players + Board + Eval), CENTER (Tabs: Report / Moves), RIGHT (Coach)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.12f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Center
                    ) {
                        PlayerBoardStrip(
                            name = topName,
                            isWhiteSide = topIsWhite,
                            accuracy = topAcc,
                            materialAdvantage = topAdv,
                            isTurn = topTurn
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EvaluationBar(
                                score = uiState.displayedScore,
                                isFlipped = uiState.isFlipped,
                                modifier = Modifier.fillMaxHeight(0.88f)
                            )
                            InteractiveChessboard(
                                boardState = boardUiState,
                                isFlipped = uiState.isFlipped,
                                boardTheme = settings.boardTheme,
                                pieceTheme = settings.pieceTheme,
                                lastMoveSquares = lastMoveSquares,
                                moveBadge = moveBadge,
                                arrows = arrows,
                                interactive = true,
                                onMoveAttempt = { from, to, promo ->
                                    viewModel.tryBoardMove(from, to, promo)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        PlayerBoardStrip(
                            name = bottomName,
                            isWhiteSide = bottomIsWhite,
                            accuracy = bottomAcc,
                            materialAdvantage = bottomAdv,
                            isTurn = bottomTurn
                        )
                    }

                    CenterReviewColumn(
                        game = game,
                        uiState = uiState,
                        onSelectTab = { viewModel.selectTab(it) },
                        onSelectPly = { viewModel.goToPly(it) },
                        onStartReview = { viewModel.startReview() },
                        onNextKey = { viewModel.nextKeyMoment() },
                        onResetExplore = { viewModel.resetExploration() },
                        modifier = Modifier
                            .weight(0.98f)
                            .fillMaxHeight()
                    )

                    RightCoachPanel(
                        uiState = uiState,
                        isSpeaking = isSpeaking,
                        isPaused = isPaused,
                        mouthOpenness = mouthOpen,
                        onSpeakOrPause = { viewModel.pauseOrResumeSpeech() },
                        onStop = { viewModel.stopSpeech() },
                        onReplay = { viewModel.replaySpeech() },
                        onToggleAutoReview = { viewModel.toggleAutoReview() },
                        onShowBest = { viewModel.toggleShowBest() },
                        onRetry = { viewModel.startRetry() },
                        onNextKey = { viewModel.nextKeyMoment() },
                        onResetExplore = { viewModel.resetExploration() },
                        modifier = Modifier
                            .weight(1.0f)
                            .fillMaxHeight()
                    )
                }
            } else if (!compactHeight) {
                // STANDARD PORTRAIT CHESS.COM LAYOUT:
                // Coach Speech Banner -> Top Player -> Pinned Eval + Board -> Bottom Player -> Tabbed Report/Moves
                val boardSize = min(maxWidth - 36.dp, maxHeight * 0.42f)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PortraitCoachBanner(
                        uiState = uiState,
                        isSpeaking = isSpeaking,
                        isPaused = isPaused,
                        mouthOpenness = mouthOpen,
                        onSpeakOrPause = { viewModel.pauseOrResumeSpeech() },
                        onToggleAutoReview = { viewModel.toggleAutoReview() },
                        onShowBest = { viewModel.toggleShowBest() },
                        onRetry = { viewModel.startRetry() },
                        onNextKey = { viewModel.nextKeyMoment() },
                        onResetExplore = { viewModel.resetExploration() }
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PlayerBoardStrip(
                            name = topName,
                            isWhiteSide = topIsWhite,
                            accuracy = topAcc,
                            materialAdvantage = topAdv,
                            isTurn = topTurn,
                            modifier = Modifier.width(boardSize + 34.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EvaluationBar(
                                score = uiState.displayedScore,
                                isFlipped = uiState.isFlipped,
                                modifier = Modifier.height(boardSize)
                            )
                            InteractiveChessboard(
                                boardState = boardUiState,
                                isFlipped = uiState.isFlipped,
                                boardTheme = settings.boardTheme,
                                pieceTheme = settings.pieceTheme,
                                lastMoveSquares = lastMoveSquares,
                                moveBadge = moveBadge,
                                arrows = arrows,
                                interactive = true,
                                onMoveAttempt = { from, to, promo ->
                                    viewModel.tryBoardMove(from, to, promo)
                                },
                                modifier = Modifier.size(boardSize)
                            )
                        }
                        PlayerBoardStrip(
                            name = bottomName,
                            isWhiteSide = bottomIsWhite,
                            accuracy = bottomAcc,
                            materialAdvantage = bottomAdv,
                            isTurn = bottomTurn,
                            modifier = Modifier.width(boardSize + 34.dp)
                        )
                    }

                    CenterReviewColumn(
                        game = game,
                        uiState = uiState,
                        onSelectTab = { viewModel.selectTab(it) },
                        onSelectPly = { viewModel.goToPly(it) },
                        onStartReview = { viewModel.startReview() },
                        onNextKey = { viewModel.nextKeyMoment() },
                        onResetExplore = { viewModel.resetExploration() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            } else {
                // COMPACT SPLIT-SCREEN FALLBACK
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    item {
                        PortraitCoachBanner(
                            uiState = uiState,
                            isSpeaking = isSpeaking,
                            isPaused = isPaused,
                            mouthOpenness = mouthOpen,
                            onSpeakOrPause = { viewModel.pauseOrResumeSpeech() },
                            onToggleAutoReview = { viewModel.toggleAutoReview() },
                            onShowBest = { viewModel.toggleShowBest() },
                            onRetry = { viewModel.startRetry() },
                            onNextKey = { viewModel.nextKeyMoment() },
                            onResetExplore = { viewModel.resetExploration() }
                        )
                    }
                    item {
                        PlayerBoardStrip(
                            name = topName,
                            isWhiteSide = topIsWhite,
                            accuracy = topAcc,
                            materialAdvantage = topAdv,
                            isTurn = topTurn
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EvaluationBar(
                                score = uiState.displayedScore,
                                isFlipped = uiState.isFlipped,
                                modifier = Modifier.height(260.dp)
                            )
                            InteractiveChessboard(
                                boardState = boardUiState,
                                isFlipped = uiState.isFlipped,
                                boardTheme = settings.boardTheme,
                                pieceTheme = settings.pieceTheme,
                                lastMoveSquares = lastMoveSquares,
                                moveBadge = moveBadge,
                                arrows = arrows,
                                interactive = true,
                                onMoveAttempt = { from, to, promo ->
                                    viewModel.tryBoardMove(from, to, promo)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        PlayerBoardStrip(
                            name = bottomName,
                            isWhiteSide = bottomIsWhite,
                            accuracy = bottomAcc,
                            materialAdvantage = bottomAdv,
                            isTurn = bottomTurn
                        )
                    }
                    item {
                        CenterReviewColumn(
                            game = game,
                            uiState = uiState,
                            onSelectTab = { viewModel.selectTab(it) },
                            onSelectPly = { viewModel.goToPly(it) },
                            onStartReview = { viewModel.startReview() },
                            onNextKey = { viewModel.nextKeyMoment() },
                            onResetExplore = { viewModel.resetExploration() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                        )
                    }
                }
            }
        }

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
                onSelectPly = { ply ->
                    viewModel.toggleSummarySheet(false)
                    viewModel.goToPly(ply)
                },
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
            .padding(horizontal = 6.dp, vertical = 4.dp),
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
                text = "Game Review",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${game.payload.opening} · ${game.result}",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilterChip(
            selected = showArrows,
            onClick = onToggleArrows,
            label = { Text("Best Arrow") },
            modifier = Modifier.padding(end = 2.dp)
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
private fun PlayerBoardStrip(
    name: String,
    isWhiteSide: Boolean,
    accuracy: Double,
    materialAdvantage: Int,
    isTurn: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = if (isWhiteSide) EvalWhite else EvalBlack,
                border = BorderStroke(
                    1.dp,
                    if (isTurn) NeonCyan else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.size(18.dp)
            ) {}
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isTurn) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (materialAdvantage > 0) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "+$materialAdvantage",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (isWhiteSide) EvalWhite else EvalBlack,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Text(
                text = "$accuracy%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isWhiteSide) EvalBlack else EvalWhite,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun PortraitCoachBanner(
    uiState: ReviewUiState,
    isSpeaking: Boolean,
    isPaused: Boolean,
    mouthOpenness: Float,
    onSpeakOrPause: () -> Unit,
    onToggleAutoReview: () -> Unit,
    onShowBest: () -> Unit,
    onRetry: () -> Unit,
    onNextKey: () -> Unit,
    onResetExplore: () -> Unit
) {
    val badgeCls = uiState.coachBadgeClassification
    val accent = badgeCls?.let { classificationColor(it) } ?: NeonCyan

    GlassCard(
        borderColor = accent.copy(alpha = 0.6f),
        cornerRadius = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimeCoachCharacter(
                    expression = uiState.coachExpression,
                    isSpeaking = isSpeaking,
                    mouthOpenness = mouthOpenness,
                    modifier = Modifier
                        .size(width = 62.dp, height = 72.dp)
                        .testTag("anime_coach_avatar")
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (badgeCls != null) {
                                ClassificationCircleIcon(
                                    classification = badgeCls,
                                    size = 20.dp
                                )
                            }
                            Text(
                                text = uiState.coachHeadline,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onSpeakOrPause,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("coach_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Filled.Pause else Icons.Filled.VolumeUp,
                                    contentDescription = if (isSpeaking) "Pause Coach" else if (isPaused) "Resume Coach" else "Speak",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onToggleAutoReview,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("auto_review_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "Auto Review",
                                    tint = if (uiState.isAutoReview) NeonCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = uiState.coachSpeechText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("coach_speech_bubble")
                    )
                }
            }

            CoachQuickActionsRow(
                uiState = uiState,
                onShowBest = onShowBest,
                onRetry = onRetry,
                onNextKey = onNextKey,
                onResetExplore = onResetExplore
            )
        }
    }
}

@Composable
private fun CoachQuickActionsRow(
    uiState: ReviewUiState,
    onShowBest: () -> Unit,
    onRetry: () -> Unit,
    onNextKey: () -> Unit,
    onResetExplore: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (uiState.canShowBestOrRetry) {
            CoachActionPill(
                label = if (uiState.isShowingBestMove) "Hide Best" else "Show Best",
                icon = Icons.Filled.Lightbulb,
                highlighted = uiState.isShowingBestMove,
                accentColor = ClassBest,
                onClick = onShowBest,
                modifier = Modifier.testTag("show_best_button")
            )
            CoachActionPill(
                label = if (uiState.isRetryMode) "Retrying" else "Retry",
                icon = Icons.Filled.Refresh,
                highlighted = uiState.isRetryMode,
                accentColor = ElectricPurple,
                onClick = onRetry,
                modifier = Modifier.testTag("retry_move_button")
            )
        } else if (uiState.exploreFen != null) {
            CoachActionPill(
                label = "Reset Board",
                icon = Icons.Filled.Refresh,
                highlighted = true,
                accentColor = ElectricPurple,
                onClick = onResetExplore
            )
        }

        Spacer(Modifier.weight(1f))

        CoachActionPill(
            label = "Next Key",
            icon = Icons.Filled.Bolt,
            highlighted = false,
            accentColor = NeonCyan,
            onClick = onNextKey,
            modifier = Modifier.testTag("next_key_moment_button")
        )
    }
}

@Composable
private fun CoachActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) accentColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, if (highlighted) accentColor else accentColor.copy(alpha = 0.45f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) accentColor else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CenterReviewColumn(
    game: AnalyzedGameDetail,
    uiState: ReviewUiState,
    onSelectTab: (ReviewTab) -> Unit,
    onSelectPly: (Int) -> Unit,
    onStartReview: () -> Unit,
    onNextKey: () -> Unit,
    onResetExplore: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            // Chess.com-style Report / Moves Segmented Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReviewTabButton(
                    title = "Report",
                    selected = uiState.selectedTab == ReviewTab.REPORT,
                    onClick = { onSelectTab(ReviewTab.REPORT) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_report")
                )
                ReviewTabButton(
                    title = "Moves (${game.payload.moves.size})",
                    selected = uiState.selectedTab == ReviewTab.MOVES,
                    onClick = { onSelectTab(ReviewTab.MOVES) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_moves")
                )
            }

            when (uiState.selectedTab) {
                ReviewTab.REPORT -> {
                    ChessComReportPanel(
                        game = game,
                        currentPly = uiState.currentPly,
                        onSelectPly = onSelectPly,
                        onStartReview = onStartReview,
                        onNextKey = onNextKey,
                        modifier = Modifier.weight(1f)
                    )
                }

                ReviewTab.MOVES -> {
                    CenterMoveAnalysisPanel(
                        game = game,
                        uiState = uiState,
                        onSelectPly = onSelectPly,
                        onResetExplore = onResetExplore,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewTabButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NeonCyan.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, if (selected) NeonCyan else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) NeonCyan else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp, horizontal = 8.dp)
        )
    }
}

@Composable
private fun ChessComReportPanel(
    game: AnalyzedGameDetail,
    currentPly: Int,
    onSelectPly: (Int) -> Unit,
    onStartReview: () -> Unit,
    onNextKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = game.payload.summary
    val keyMoves = remember(game.id) {
        game.payload.moves.filter {
            it.classification in setOf(
                MoveClassification.BRILLIANT,
                MoveClassification.GREAT,
                MoveClassification.BLUNDER,
                MoveClassification.MISTAKE,
                MoveClassification.MISSED_WIN
            )
        }.take(10)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Primary Start Review CTA + Next Key
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onStartReview,
                colors = ButtonDefaults.buttonColors(containerColor = ClassBest),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("start_review_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = EvalWhite)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (currentPly == 0) "Start Review" else "Restart Review",
                    color = EvalWhite,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = onNextKey,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Key Move")
            }
        }

        // Interactive Evaluation Graph
        EvaluationGraph(
            moves = game.payload.moves,
            selectedPly = currentPly,
            onSelectPly = onSelectPly
        )

        // Side-by-Side Chess.com Accuracy Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EvalWhite,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = game.whiteName,
                        style = MaterialTheme.typography.labelSmall,
                        color = EvalBlack.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.white.accuracy}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = EvalBlack,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Accuracy",
                        style = MaterialTheme.typography.labelSmall,
                        color = EvalBlack.copy(alpha = 0.62f)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EvalBlack,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = game.blackName,
                        style = MaterialTheme.typography.labelSmall,
                        color = EvalWhite.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.black.accuracy}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = EvalWhite,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Accuracy",
                        style = MaterialTheme.typography.labelSmall,
                        color = EvalWhite.copy(alpha = 0.62f)
                    )
                }
            }
        }

        // Key Turning Points Strip
        if (keyMoves.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Key Moments",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = NeonCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(keyMoves) { km ->
                        val color = classificationColor(km.classification)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = color.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.6f)),
                            modifier = Modifier.clickable { onSelectPly(km.ply) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                ClassificationCircleIcon(classification = km.classification, size = 16.dp)
                                Text(
                                    text = "${km.moveNumber}.${if (km.isWhite) "" else ".."} ${km.san}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full Chess.com Classification Breakdown
        SummaryClassificationTable(white = summary.white, black = summary.black)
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

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (uiState.exploreFen != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.isShowingBestMove) "Best Move Preview" else if (uiState.isRetryMode) "Retry Mode" else "Exploring Variation",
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
                    ClassificationCircleIcon(classification = currentMove.classification, size = 20.dp)
                    Text(
                        text = "${currentMove.moveNumber}.${if (currentMove.isWhite) "" else ".."} ${currentMove.san}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = currentMove.classification.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = classificationColor(currentMove.classification),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "${currentMove.scoreAfter.formatDisplay()} · Best ${currentMove.bestMoveSan}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }
        }

        // Compact clickable Evaluation Graph right above the paired moves
        EvaluationGraph(
            moves = moves,
            selectedPly = uiState.currentPly,
            onSelectPly = onSelectPly,
            modifier = Modifier.height(68.dp)
        )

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
                        modifier = Modifier.width(28.dp)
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
        color = if (selected) badgeColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = if (selected) BorderStroke(1.dp, badgeColor) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = move.san,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
            ClassificationCircleIcon(
                classification = move.classification,
                size = 16.dp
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
    onShowBest: () -> Unit,
    onRetry: () -> Unit,
    onNextKey: () -> Unit,
    onResetExplore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeCls = uiState.coachBadgeClassification
    val accent = badgeCls?.let { classificationColor(it) } ?: NeonCyan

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
            AnimeCoachCharacter(
                expression = uiState.coachExpression,
                isSpeaking = isSpeaking,
                mouthOpenness = mouthOpenness,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.50f)
                    .testTag("anime_coach_avatar")
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.50f)
            ) {
                LazyColumn(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (badgeCls != null) {
                                ClassificationCircleIcon(classification = badgeCls, size = 20.dp)
                            }
                            Text(
                                text = uiState.coachHeadline,
                                style = MaterialTheme.typography.titleSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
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

            CoachQuickActionsRow(
                uiState = uiState,
                onShowBest = onShowBest,
                onRetry = onRetry,
                onNextKey = onNextKey,
                onResetExplore = onResetExplore
            )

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
                .padding(horizontal = 10.dp, vertical = 2.dp)
        ) {
            if (totalPlies > 0) {
                Slider(
                    value = uiState.currentPly.toFloat(),
                    onValueChange = { onScrubPly(it.toInt()) },
                    valueRange = 0f..totalPlies.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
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
                    Text("Report", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun GameSummarySheetContent(
    game: AnalyzedGameDetail,
    onSelectPly: (Int) -> Unit,
    onOpenAdvancedAnalysis: () -> Unit
) {
    val summary = game.payload.summary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Game Report · ${game.result}",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${game.whiteName} vs ${game.blackName} · ${summary.totalMoves} moves · ${game.payload.opening}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        EvaluationGraph(
            moves = game.payload.moves,
            selectedPly = 0,
            onSelectPly = onSelectPly
        )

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

        SummaryClassificationTable(white = summary.white, black = summary.black)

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
        Triple(MoveClassification.EXCELLENT, white.excellent, black.excellent),
        Triple(MoveClassification.GOOD, white.good, black.good),
        Triple(MoveClassification.BOOK, white.book, black.book),
        Triple(MoveClassification.INACCURACY, white.inaccuracy, black.inaccuracy),
        Triple(MoveClassification.MISTAKE, white.mistake, black.mistake),
        Triple(MoveClassification.BLUNDER, white.blunder, black.blunder),
        Triple(MoveClassification.MISSED_WIN, white.missedWin, black.missedWin)
    )
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        rows.forEach { (cls, wCount, bCount) ->
            val clsColor = classificationColor(cls)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = wCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (wCount > 0) clsColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(36.dp),
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.widthIn(min = 128.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    ClassificationCircleIcon(classification = cls, size = 18.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = cls.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = clsColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = bCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (bCount > 0) clsColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(36.dp),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
