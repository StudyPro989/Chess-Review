package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.engine.MoveClassifier
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.EngineScore
import com.example.chess.model.MoveClassification
import com.example.ui.theme.ClassBest
import com.example.ui.theme.ClassBlunder
import com.example.ui.theme.ClassBook
import com.example.ui.theme.ClassBrilliant
import com.example.ui.theme.ClassExcellent
import com.example.ui.theme.ClassGood
import com.example.ui.theme.ClassGreat
import com.example.ui.theme.ClassInaccuracy
import com.example.ui.theme.ClassMissedWin
import com.example.ui.theme.ClassMistake
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.EvalBlack
import com.example.ui.theme.EvalWhite
import com.example.ui.theme.LocalChessColors
import com.example.ui.theme.NeonCyan

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LocalChessColors.current.glassBorder,
    cornerRadius: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val chessColors = LocalChessColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = chessColors.glassSurface,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 4.dp
    ) {
        Column(content = content)
    }
}

fun classificationColor(classification: MoveClassification): Color = when (classification) {
    MoveClassification.BRILLIANT -> ClassBrilliant
    MoveClassification.GREAT -> ClassGreat
    MoveClassification.BEST -> ClassBest
    MoveClassification.EXCELLENT -> ClassExcellent
    MoveClassification.GOOD -> ClassGood
    MoveClassification.BOOK -> ClassBook
    MoveClassification.INACCURACY -> ClassInaccuracy
    MoveClassification.MISTAKE -> ClassMistake
    MoveClassification.BLUNDER -> ClassBlunder
    MoveClassification.MISSED_WIN -> ClassMissedWin
}

@Composable
fun ClassificationBadge(
    classification: MoveClassification,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true
) {
    val color = classificationColor(classification)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = classification.symbol,
                color = color,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            if (showLabel) {
                Text(
                    text = classification.label,
                    color = color,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Animated vertical evaluation bar showing White vs Black advantage.
 */
@Composable
fun EvaluationBar(
    score: EngineScore,
    isFlipped: Boolean,
    modifier: Modifier = Modifier
) {
    val whiteFractionTarget = MoveClassifier.whiteWinProbability(score).toFloat().coerceIn(0.04f, 0.96f)
    val animatedWhiteFrac by animateFloatAsState(
        targetValue = whiteFractionTarget,
        animationSpec = tween(durationMillis = 360),
        label = "eval_bar"
    )
    val topColor = if (isFlipped) EvalWhite else EvalBlack
    val bottomColor = if (isFlipped) EvalBlack else EvalWhite
    val topFraction = if (isFlipped) animatedWhiteFrac else (1f - animatedWhiteFrac)
    val scoreText = score.formatDisplay()

    Box(
        modifier = modifier
            .width(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bottomColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(topFraction)
                .background(topColor)
                .align(Alignment.TopCenter)
        )
        val whiteWinning = whiteFractionTarget >= 0.5f
        Text(
            text = scoreText,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
            color = if (whiteWinning) EvalBlack else EvalWhite,
            modifier = Modifier
                .align(if (whiteWinning != isFlipped) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(vertical = 4.dp)
        )
    }
}

/**
 * Interactive evaluation graph across all plies with tap-to-jump support.
 */
@Composable
fun EvaluationGraph(
    moves: List<AnalyzedMove>,
    selectedPly: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = LocalChessColors.current.glassBorder
    GlassCard(
        modifier = modifier,
        borderColor = borderColor,
        cornerRadius = 14.dp
    ) {
        if (moves.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Evaluation graph unavailable",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@GlassCard
        }

        val values = listOf(0f) + moves.map { it.scoreAfter.toEvalGraphValue() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .pointerInput(moves.size) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width).coerceIn(0f, 1f)
                        val ply = (frac * moves.size).toInt().coerceIn(0, moves.size)
                        onSelectPly(ply)
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val midY = h / 2f
            val stepX = if (values.size > 1) w / (values.size - 1) else w

            // Center 0.00 line
            drawLine(
                color = Color.White.copy(alpha = 0.16f),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.5f
            )

            val linePath = Path()
            val fillPath = Path()
            fillPath.moveTo(0f, midY)

            values.forEachIndexed { idx, v ->
                val x = idx * stepX
                val normalized = (v / 10f).coerceIn(-1f, 1f)
                val y = midY - normalized * (h * 0.46f)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                }
                fillPath.lineTo(x, y)
            }
            fillPath.lineTo((values.size - 1) * stepX, midY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = 0.28f),
                        ElectricPurple.copy(alpha = 0.14f)
                    )
                )
            )
            drawPath(
                path = linePath,
                color = NeonCyan,
                style = Stroke(width = 2.6f, cap = StrokeCap.Round)
            )

            // Key move markers (Brilliant / Blunder / Mistake)
            moves.forEachIndexed { idx, m ->
                if (m.classification == MoveClassification.BRILLIANT ||
                    m.classification == MoveClassification.BLUNDER ||
                    m.classification == MoveClassification.MISSED_WIN
                ) {
                    val x = (idx + 1) * stepX
                    val y = midY - (m.scoreAfter.toEvalGraphValue() / 10f).coerceIn(-1f, 1f) * (h * 0.46f)
                    drawCircle(
                        color = classificationColor(m.classification),
                        radius = 4.5f,
                        center = Offset(x, y)
                    )
                }
            }

            // Selected ply cursor
            val curX = selectedPly.coerceIn(0, values.size - 1) * stepX
            val curY = midY - (values[selectedPly.coerceIn(0, values.size - 1)] / 10f).coerceIn(-1f, 1f) * (h * 0.46f)
            drawLine(
                color = ElectricPurple.copy(alpha = 0.85f),
                start = Offset(curX, 0f),
                end = Offset(curX, h),
                strokeWidth = 2f
            )
            drawCircle(
                color = Color.White,
                radius = 5.5f,
                center = Offset(curX, curY)
            )
        }
    }
}
