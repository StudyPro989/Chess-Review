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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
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
 * Compact circular move classification badge matching the on-board Chess.com mark.
 */
@Composable
fun ClassificationCircleIcon(
    classification: MoveClassification,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val badgeColor = classificationColor(classification)
    val inkColor = when (classification) {
        MoveClassification.INACCURACY,
        MoveClassification.GOOD,
        MoveClassification.EXCELLENT -> EvalBlack
        else -> EvalWhite
    }

    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        drawCircle(
            color = badgeColor,
            radius = radius,
            center = center
        )
        drawCircle(
            color = EvalWhite.copy(alpha = 0.72f),
            radius = radius,
            center = center,
            style = Stroke(width = (radius * 0.12f).coerceAtLeast(1f))
        )

        val iconStroke = Stroke(
            width = (radius * 0.22f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        when (classification) {
            MoveClassification.BEST -> {
                val outerR = radius * 0.58f
                val innerR = radius * 0.26f
                val starPath = Path().apply {
                    for (i in 0 until 10) {
                        val r = if (i % 2 == 0) outerR else innerR
                        val angle = (-PI / 2.0) + i * (PI / 5.0)
                        val px = center.x + (r * cos(angle)).toFloat()
                        val py = center.y + (r * sin(angle)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(path = starPath, color = inkColor)
            }

            MoveClassification.EXCELLENT -> {
                val checkPath = Path().apply {
                    moveTo(center.x - radius * 0.38f, center.y + radius * 0.04f)
                    lineTo(center.x - radius * 0.10f, center.y + radius * 0.34f)
                    lineTo(center.x + radius * 0.42f, center.y - radius * 0.28f)
                }
                drawPath(path = checkPath, color = inkColor, style = iconStroke)
            }

            MoveClassification.GOOD -> {
                drawCircle(
                    color = inkColor,
                    radius = radius * 0.35f,
                    center = center,
                    style = iconStroke
                )
            }

            MoveClassification.BOOK -> {
                val bookW = radius * 0.46f
                val bookH = radius * 0.34f
                val bookStroke = Stroke(
                    width = (radius * 0.15f).coerceAtLeast(1.1f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                val bookPath = Path().apply {
                    moveTo(center.x, center.y - bookH * 0.55f)
                    lineTo(center.x - bookW, center.y - bookH * 0.85f)
                    lineTo(center.x - bookW, center.y + bookH * 0.65f)
                    lineTo(center.x, center.y + bookH * 0.90f)
                    lineTo(center.x + bookW, center.y + bookH * 0.65f)
                    lineTo(center.x + bookW, center.y - bookH * 0.85f)
                    close()
                }
                drawPath(path = bookPath, color = inkColor, style = bookStroke)
                drawLine(
                    color = inkColor,
                    start = Offset(center.x, center.y - bookH * 0.55f),
                    end = Offset(center.x, center.y + bookH * 0.90f),
                    strokeWidth = bookStroke.width,
                    cap = StrokeCap.Round
                )
            }

            MoveClassification.MISSED_WIN -> {
                val arm = radius * 0.36f
                drawLine(
                    color = inkColor,
                    start = Offset(center.x - arm, center.y - arm),
                    end = Offset(center.x + arm, center.y + arm),
                    strokeWidth = iconStroke.width,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = inkColor,
                    start = Offset(center.x + arm, center.y - arm),
                    end = Offset(center.x - arm, center.y + arm),
                    strokeWidth = iconStroke.width,
                    cap = StrokeCap.Round
                )
            }

            MoveClassification.BRILLIANT,
            MoveClassification.GREAT,
            MoveClassification.INACCURACY,
            MoveClassification.MISTAKE,
            MoveClassification.BLUNDER -> {
                val mark = classification.symbol
                val fontSize = (if (mark.length > 1) radius * 0.94f else radius * 1.16f).toSp()
                val layout = measurer.measure(
                    text = AnnotatedString(mark),
                    style = TextStyle(
                        color = inkColor,
                        fontSize = fontSize,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        x = center.x - layout.size.width / 2f,
                        y = center.y - layout.size.height / 2f
                    )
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

            // Dark base background for Chess.com black-advantage contrast
            drawRect(color = EvalBlack.copy(alpha = 0.55f))

            // Center 0.00 line
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.5f
            )

            val linePath = Path()
            val whiteFillPath = Path().apply { moveTo(0f, h) }
            val evalLinePoints = values.mapIndexed { idx, v ->
                val x = idx * stepX
                val normalized = (v / 10f).coerceIn(-1f, 1f)
                val y = midY - normalized * (h * 0.46f)
                Offset(x, y)
            }

            evalLinePoints.forEachIndexed { idx, pt ->
                if (idx == 0) linePath.moveTo(pt.x, pt.y) else linePath.lineTo(pt.x, pt.y)
                whiteFillPath.lineTo(pt.x, pt.y)
            }
            whiteFillPath.lineTo((values.size - 1) * stepX, h)
            whiteFillPath.close()

            // White area below the evaluation curve (Chess.com style)
            drawPath(
                path = whiteFillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        EvalWhite.copy(alpha = 0.85f),
                        NeonCyan.copy(alpha = 0.35f)
                    )
                )
            )
            drawPath(
                path = linePath,
                color = NeonCyan,
                style = Stroke(width = 2.4f, cap = StrokeCap.Round)
            )

            // Key move markers (Brilliant / Great / Mistake / Blunder / Missed Win)
            moves.forEachIndexed { idx, m ->
                if (m.classification == MoveClassification.BRILLIANT ||
                    m.classification == MoveClassification.GREAT ||
                    m.classification == MoveClassification.MISTAKE ||
                    m.classification == MoveClassification.BLUNDER ||
                    m.classification == MoveClassification.MISSED_WIN
                ) {
                    val x = (idx + 1) * stepX
                    val y = midY - (m.scoreAfter.toEvalGraphValue() / 10f).coerceIn(-1f, 1f) * (h * 0.46f)
                    drawCircle(
                        color = classificationColor(m.classification),
                        radius = 4.2f,
                        center = Offset(x, y)
                    )
                }
            }

            // Selected ply cursor
            val curIdx = selectedPly.coerceIn(0, values.size - 1)
            val curX = curIdx * stepX
            val curY = midY - (values[curIdx] / 10f).coerceIn(-1f, 1f) * (h * 0.46f)
            drawLine(
                color = ElectricPurple.copy(alpha = 0.9f),
                start = Offset(curX, 0f),
                end = Offset(curX, h),
                strokeWidth = 2.2f
            )
            drawCircle(
                color = NeonCyan,
                radius = 6f,
                center = Offset(curX, curY)
            )
            drawCircle(
                color = EvalWhite,
                radius = 3.2f,
                center = Offset(curX, curY)
            )
        }
    }
}
