package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.model.BoardTheme
import com.example.chess.model.MoveClassification
import com.example.chess.model.PieceTheme
import com.example.chess.pgn.BoardUiState
import com.example.chess.pgn.ChessBoardHelper
import com.example.ui.theme.ClassicDarkSquare
import com.example.ui.theme.ClassicLightSquare
import com.example.ui.theme.CyberDarkSquare
import com.example.ui.theme.CyberLightSquare
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.EmeraldDarkSquare
import com.example.ui.theme.EmeraldLightSquare
import com.example.ui.theme.EvalBlack
import com.example.ui.theme.EvalWhite
import com.example.ui.theme.HighlightCheck
import com.example.ui.theme.HighlightLastMove
import com.example.ui.theme.HighlightLegalDot
import com.example.ui.theme.HighlightSelected
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.WalnutDarkSquare
import com.example.ui.theme.WalnutLightSquare
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class BoardArrow(
    val from: Square,
    val to: Square,
    val color: Color = NeonCyan
)

@Composable
fun InteractiveChessboard(
    boardState: BoardUiState,
    isFlipped: Boolean,
    boardTheme: BoardTheme,
    pieceTheme: PieceTheme,
    lastMoveSquares: Pair<Square, Square>? = null,
    moveBadge: Pair<Square, MoveClassification>? = null,
    arrows: List<BoardArrow> = emptyList(),
    interactive: Boolean = true,
    onMoveAttempt: ((from: Square, to: Square, promotion: PieceType) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedSquare by remember(boardState.fen) { mutableStateOf<Square?>(null) }
    var legalTargets by remember(boardState.fen) { mutableStateOf<Set<Square>>(emptySet()) }
    var draggingSquare by remember(boardState.fen) { mutableStateOf<Square?>(null) }
    var dragPosition by remember { mutableStateOf<Offset?>(null) }
    var pendingPromotion by remember { mutableStateOf<Pair<Square, Square>?>(null) }

    val textMeasurer = rememberTextMeasurer()
    val (lightColor, darkColor) = remember(boardTheme) {
        when (boardTheme) {
            BoardTheme.CYBER_NAVY -> CyberLightSquare to CyberDarkSquare
            BoardTheme.CLASSIC_SLATE -> ClassicLightSquare to ClassicDarkSquare
            BoardTheme.EMERALD_TOURNAMENT -> EmeraldLightSquare to EmeraldDarkSquare
            BoardTheme.WARM_WALNUT -> WalnutLightSquare to WalnutDarkSquare
        }
    }

    fun handleSquareSelection(sq: Square) {
        if (!interactive || onMoveAttempt == null) return
        val currentSelected = selectedSquare
        if (currentSelected != null && sq in legalTargets) {
            if (ChessBoardHelper.isPromotionMove(boardState.fen, currentSelected, sq)) {
                pendingPromotion = currentSelected to sq
            } else {
                onMoveAttempt(currentSelected, sq, PieceType.NONE)
            }
            selectedSquare = null
            legalTargets = emptySet()
            return
        }

        val pieceAtSq = boardState.pieces[sq]
        if (pieceAtSq != null && pieceAtSq.pieceSide == boardState.sideToMove) {
            if (selectedSquare == sq) {
                selectedSquare = null
                legalTargets = emptySet()
            } else {
                selectedSquare = sq
                legalTargets = ChessBoardHelper.legalTargetsFrom(boardState.fen, sq)
            }
        } else {
            selectedSquare = null
            legalTargets = emptySet()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .testTag("interactive_chessboard")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(boardState.fen, isFlipped, interactive) {
                    if (!interactive) return@pointerInput
                    detectTapGestures { offset ->
                        val squareSize = size.width / 8f
                        val sq = offsetToSquare(offset, squareSize, isFlipped) ?: return@detectTapGestures
                        handleSquareSelection(sq)
                    }
                }
                .pointerInput(boardState.fen, isFlipped, interactive) {
                    if (!interactive || onMoveAttempt == null) return@pointerInput
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val squareSize = size.width / 8f
                            val sq = offsetToSquare(startOffset, squareSize, isFlipped)
                            val piece = sq?.let { boardState.pieces[it] }
                            if (sq != null && piece != null && piece.pieceSide == boardState.sideToMove) {
                                draggingSquare = sq
                                dragPosition = startOffset
                                selectedSquare = sq
                                legalTargets = ChessBoardHelper.legalTargetsFrom(boardState.fen, sq)
                            }
                        },
                        onDrag = { change, _ ->
                            if (draggingSquare != null) {
                                change.consume()
                                dragPosition = change.position
                            }
                        },
                        onDragEnd = {
                            val fromSq = draggingSquare
                            val dropPos = dragPosition
                            val squareSize = size.width / 8f
                            if (fromSq != null && dropPos != null) {
                                val toSq = offsetToSquare(dropPos, squareSize, isFlipped)
                                if (toSq != null && toSq in legalTargets) {
                                    if (ChessBoardHelper.isPromotionMove(boardState.fen, fromSq, toSq)) {
                                        pendingPromotion = fromSq to toSq
                                    } else {
                                        onMoveAttempt(fromSq, toSq, PieceType.NONE)
                                    }
                                    selectedSquare = null
                                    legalTargets = emptySet()
                                }
                            }
                            draggingSquare = null
                            dragPosition = null
                        },
                        onDragCancel = {
                            draggingSquare = null
                            dragPosition = null
                        }
                    )
                }
        ) {
            val sqSize = size.width / 8f

            // 1. Draw 8x8 Squares & Highlights
            for (rankIdx in 0..7) {
                for (fileIdx in 0..7) {
                    val boardFile = if (isFlipped) 7 - fileIdx else fileIdx
                    val boardRank = if (isFlipped) rankIdx else 7 - rankIdx
                    val sq = Square.entries[boardRank * 8 + boardFile]
                    val isLight = (boardFile + boardRank) % 2 == 1
                    val topLeft = Offset(fileIdx * sqSize, rankIdx * sqSize)

                    drawRect(
                        color = if (isLight) lightColor else darkColor,
                        topLeft = topLeft,
                        size = Size(sqSize, sqSize)
                    )

                    if (lastMoveSquares != null && (sq == lastMoveSquares.first || sq == lastMoveSquares.second)) {
                        drawRect(
                            color = HighlightLastMove,
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                    }

                    if (sq == selectedSquare) {
                        drawRect(
                            color = HighlightSelected,
                            topLeft = topLeft,
                            size = Size(sqSize, sqSize)
                        )
                    }

                    if (sq == boardState.checkedKingSquare) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(HighlightCheck, Color.Transparent),
                                center = Offset(topLeft.x + sqSize / 2f, topLeft.y + sqSize / 2f),
                                radius = sqSize * 0.56f
                            ),
                            radius = sqSize * 0.56f,
                            center = Offset(topLeft.x + sqSize / 2f, topLeft.y + sqSize / 2f)
                        )
                    }

                    // Coordinates on bottom rank & left file
                    if (rankIdx == 7) {
                        val fileLabel = ('a' + boardFile).toString()
                        drawCoordinateText(
                            measurer = textMeasurer,
                            text = fileLabel,
                            color = if (isLight) darkColor else lightColor,
                            topLeft = Offset(topLeft.x + sqSize * 0.78f, topLeft.y + sqSize * 0.72f),
                            sqSize = sqSize
                        )
                    }
                    if (fileIdx == 0) {
                        val rankLabel = (boardRank + 1).toString()
                        drawCoordinateText(
                            measurer = textMeasurer,
                            text = rankLabel,
                            color = if (isLight) darkColor else lightColor,
                            topLeft = Offset(topLeft.x + sqSize * 0.08f, topLeft.y + sqSize * 0.06f),
                            sqSize = sqSize
                        )
                    }
                }
            }

            // 2. Draw Legal Move Dots/Rings
            for (target in legalTargets) {
                val center = squareToCenterOffset(target, sqSize, isFlipped)
                val hasPiece = boardState.pieces.containsKey(target)
                if (hasPiece) {
                    drawCircle(
                        color = HighlightLegalDot,
                        radius = sqSize * 0.44f,
                        center = center,
                        style = Stroke(width = sqSize * 0.08f)
                    )
                } else {
                    drawCircle(
                        color = HighlightLegalDot,
                        radius = sqSize * 0.16f,
                        center = center
                    )
                }
            }

            // 3. Draw Static Pieces (skip piece being dragged)
            boardState.pieces.forEach { (sq, piece) ->
                if (sq != draggingSquare) {
                    val center = squareToCenterOffset(sq, sqSize, isFlipped)
                    drawChessPiece(
                        piece = piece,
                        center = center,
                        squareSize = sqSize,
                        theme = pieceTheme
                    )
                }
            }

            // 4. Draw Engine Arrows
            arrows.forEach { arrow ->
                val start = squareToCenterOffset(arrow.from, sqSize, isFlipped)
                val end = squareToCenterOffset(arrow.to, sqSize, isFlipped)
                drawEngineArrow(start = start, end = end, color = arrow.color, sqSize = sqSize)
            }

            // 5. Draw Circular Classification Mark Badge near the moved piece
            if (moveBadge != null && draggingSquare != moveBadge.first) {
                drawMoveClassificationCircle(
                    square = moveBadge.first,
                    classification = moveBadge.second,
                    sqSize = sqSize,
                    isFlipped = isFlipped,
                    measurer = textMeasurer
                )
            }

            // 6. Draw Floating Dragged Piece
            val dragSq = draggingSquare
            val dragPos = dragPosition
            if (dragSq != null && dragPos != null) {
                val draggedPiece = boardState.pieces[dragSq]
                if (draggedPiece != null) {
                    drawChessPiece(
                        piece = draggedPiece,
                        center = dragPos,
                        squareSize = sqSize * 1.16f,
                        theme = pieceTheme
                    )
                }
            }
        }
    }

    pendingPromotion?.let { (fromSq, toSq) ->
        PromotionChooserDialog(
            isWhite = boardState.sideToMove == Side.WHITE,
            onSelect = { promoType ->
                pendingPromotion = null
                onMoveAttempt?.invoke(fromSq, toSq, promoType)
            },
            onDismiss = { pendingPromotion = null }
        )
    }
}

@Composable
private fun PromotionChooserDialog(
    isWhite: Boolean,
    onSelect: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        PieceType.QUEEN to "Queen",
        PieceType.ROOK to "Rook",
        PieceType.BISHOP to "Bishop",
        PieceType.KNIGHT to "Knight"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Promote Pawn", style = MaterialTheme.typography.titleLarge) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                options.forEach { (type, label) ->
                    val piece = Piece.make(if (isWhite) Side.WHITE else Side.BLACK, type)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(64.dp)
                            .clickable { onSelect(type) }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(4.dp)
                        ) {
                            Canvas(modifier = Modifier.size(36.dp)) {
                                drawChessPiece(
                                    piece = piece,
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    squareSize = size.width,
                                    theme = PieceTheme.NEO_VECTOR
                                )
                            }
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {}
    )
}

private fun offsetToSquare(offset: Offset, sqSize: Float, isFlipped: Boolean): Square? {
    val col = (offset.x / sqSize).toInt().coerceIn(0, 7)
    val row = (offset.y / sqSize).toInt().coerceIn(0, 7)
    val boardFile = if (isFlipped) 7 - col else col
    val boardRank = if (isFlipped) row else 7 - row
    val index = boardRank * 8 + boardFile
    return Square.entries.getOrNull(index)?.takeIf { it != Square.NONE }
}

private fun squareToCenterOffset(sq: Square, sqSize: Float, isFlipped: Boolean): Offset {
    val boardFile = sq.file.ordinal
    val boardRank = sq.rank.ordinal
    val col = if (isFlipped) 7 - boardFile else boardFile
    val row = if (isFlipped) boardRank else 7 - boardRank
    return Offset(col * sqSize + sqSize / 2f, row * sqSize + sqSize / 2f)
}

private fun DrawScope.drawCoordinateText(
    measurer: TextMeasurer,
    text: String,
    color: Color,
    topLeft: Offset,
    sqSize: Float
) {
    val fontSize = (sqSize * 0.21f).coerceIn(8f, 13f).sp
    drawText(
        textMeasurer = measurer,
        text = text,
        topLeft = topLeft,
        style = TextStyle(
            color = color.copy(alpha = 0.85f),
            fontSize = fontSize,
            fontWeight = FontWeight.Bold
        )
    )
}

private fun DrawScope.drawEngineArrow(
    start: Offset,
    end: Offset,
    color: Color,
    sqSize: Float
) {
    val angle = atan2(end.y - start.y, end.x - start.x)
    val headLen = sqSize * 0.28f
    val shorten = sqSize * 0.14f
    val adjStart = Offset(
        start.x + cos(angle) * shorten * 0.5f,
        start.y + sin(angle) * shorten * 0.5f
    )
    val adjEnd = Offset(
        end.x - cos(angle) * shorten,
        end.y - sin(angle) * shorten
    )

    drawLine(
        color = color.copy(alpha = 0.82f),
        start = adjStart,
        end = Offset(
            adjEnd.x - cos(angle) * headLen * 0.5f,
            adjEnd.y - sin(angle) * headLen * 0.5f
        ),
        strokeWidth = sqSize * 0.12f,
        cap = StrokeCap.Round
    )

    val p1 = adjEnd
    val p2 = Offset(
        adjEnd.x - headLen * cos(angle - 0.52f),
        adjEnd.y - headLen * sin(angle - 0.52f)
    )
    val p3 = Offset(
        adjEnd.x - headLen * cos(angle + 0.52f),
        adjEnd.y - headLen * sin(angle + 0.52f)
    )
    val headPath = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path = headPath, color = color.copy(alpha = 0.92f))
}

/**
 * Draws crisp vector chess pieces across all 6 piece types and both colors.
 */
fun DrawScope.drawChessPiece(
    piece: Piece,
    center: Offset,
    squareSize: Float,
    theme: PieceTheme
) {
    if (piece == Piece.NONE) return
    val isWhite = piece.pieceSide == Side.WHITE
    val s = squareSize * 0.40f

    val fill = when (theme) {
        PieceTheme.NEO_VECTOR -> if (isWhite) Color(0xFFF8FAFC) else Color(0xFF0F172A)
        PieceTheme.CLASSIC_STAUNTON -> if (isWhite) Color(0xFFFFF8E7) else Color(0xFF23272E)
        PieceTheme.HIGH_CONTRAST -> if (isWhite) Color.White else Color.Black
    }
    val stroke = when (theme) {
        PieceTheme.NEO_VECTOR -> if (isWhite) Color(0xFF1E293B) else NeonCyan.copy(alpha = 0.85f)
        PieceTheme.CLASSIC_STAUNTON -> if (isWhite) Color(0xFF33291E) else Color(0xFFD1D5DB)
        PieceTheme.HIGH_CONTRAST -> if (isWhite) Color.Black else Color(0xFF00D4FF)
    }
    val accent = when {
        isWhite && theme == PieceTheme.NEO_VECTOR -> Color(0xFFCBD5E1)
        !isWhite && theme == PieceTheme.NEO_VECTOR -> ElectricPurple.copy(alpha = 0.65f)
        isWhite -> Color(0xFFD6C7A9)
        else -> Color(0xFF9CA3AF)
    }

    val strokeStyle = Stroke(
        width = (s * 0.11f).coerceAtLeast(1.5f),
        join = StrokeJoin.Round,
        cap = StrokeCap.Round
    )

    // Subtle piece drop shadow
    drawOval(
        color = Color(0x44000000),
        topLeft = Offset(center.x - s * 0.72f, center.y + s * 0.66f),
        size = Size(s * 1.44f, s * 0.28f)
    )

    when (piece.pieceType) {
        PieceType.PAWN -> {
            val base = Path().apply {
                moveTo(center.x - s * 0.56f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.56f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.42f, center.y + s * 0.50f)
                quadraticTo(center.x + s * 0.22f, center.y + s * 0.12f, center.x + s * 0.18f, center.y - s * 0.08f)
                lineTo(center.x - s * 0.18f, center.y - s * 0.08f)
                quadraticTo(center.x - s * 0.22f, center.y + s * 0.12f, center.x - s * 0.42f, center.y + s * 0.50f)
                close()
            }
            drawPath(base, fill)
            drawPath(base, stroke, style = strokeStyle)
            // Collar
            drawRoundRect(
                color = fill,
                topLeft = Offset(center.x - s * 0.30f, center.y - s * 0.18f),
                size = Size(s * 0.60f, s * 0.14f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.07f)
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(center.x - s * 0.30f, center.y - s * 0.18f),
                size = Size(s * 0.60f, s * 0.14f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.07f),
                style = strokeStyle
            )
            // Head
            drawCircle(color = fill, radius = s * 0.28f, center = Offset(center.x, center.y - s * 0.46f))
            drawCircle(color = stroke, radius = s * 0.28f, center = Offset(center.x, center.y - s * 0.46f), style = strokeStyle)
        }

        PieceType.ROOK -> {
            val rookPath = Path().apply {
                moveTo(center.x - s * 0.62f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.62f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.54f, center.y + s * 0.52f)
                lineTo(center.x + s * 0.42f, center.y + s * 0.44f)
                lineTo(center.x + s * 0.38f, center.y - s * 0.28f)
                lineTo(center.x + s * 0.54f, center.y - s * 0.42f)
                lineTo(center.x + s * 0.54f, center.y - s * 0.78f)
                lineTo(center.x + s * 0.30f, center.y - s * 0.78f)
                lineTo(center.x + s * 0.30f, center.y - s * 0.56f)
                lineTo(center.x + s * 0.12f, center.y - s * 0.56f)
                lineTo(center.x + s * 0.12f, center.y - s * 0.78f)
                lineTo(center.x - s * 0.12f, center.y - s * 0.78f)
                lineTo(center.x - s * 0.12f, center.y - s * 0.56f)
                lineTo(center.x - s * 0.30f, center.y - s * 0.56f)
                lineTo(center.x - s * 0.30f, center.y - s * 0.78f)
                lineTo(center.x - s * 0.54f, center.y - s * 0.78f)
                lineTo(center.x - s * 0.54f, center.y - s * 0.42f)
                lineTo(center.x - s * 0.38f, center.y - s * 0.28f)
                lineTo(center.x - s * 0.42f, center.y + s * 0.44f)
                lineTo(center.x - s * 0.54f, center.y + s * 0.52f)
                close()
            }
            drawPath(rookPath, fill)
            drawPath(rookPath, stroke, style = strokeStyle)
            drawLine(accent, Offset(center.x - s * 0.44f, center.y + s * 0.50f), Offset(center.x + s * 0.44f, center.y + s * 0.50f), strokeWidth = s * 0.09f)
        }

        PieceType.KNIGHT -> {
            val knightPath = Path().apply {
                moveTo(center.x - s * 0.60f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.62f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.52f, center.y + s * 0.48f)
                quadraticTo(center.x + s * 0.46f, center.y + s * 0.05f, center.x + s * 0.12f, center.y - s * 0.08f)
                lineTo(center.x + s * 0.48f, center.y - s * 0.14f)
                lineTo(center.x + s * 0.64f, center.y - s * 0.32f)
                lineTo(center.x + s * 0.28f, center.y - s * 0.62f)
                lineTo(center.x + s * 0.14f, center.y - s * 0.86f)
                lineTo(center.x - s * 0.08f, center.y - s * 0.68f)
                quadraticTo(center.x - s * 0.54f, center.y - s * 0.44f, center.x - s * 0.56f, center.y + s * 0.12f)
                quadraticTo(center.x - s * 0.44f, center.y + s * 0.34f, center.x - s * 0.48f, center.y + s * 0.50f)
                close()
            }
            drawPath(knightPath, fill)
            drawPath(knightPath, stroke, style = strokeStyle)
            drawCircle(color = stroke, radius = s * 0.07f, center = Offset(center.x + s * 0.14f, center.y - s * 0.44f))
        }

        PieceType.BISHOP -> {
            val bishopBody = Path().apply {
                moveTo(center.x - s * 0.58f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.58f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.42f, center.y + s * 0.50f)
                quadraticTo(center.x + s * 0.44f, center.y - s * 0.25f, center.x, center.y - s * 0.68f)
                quadraticTo(center.x - s * 0.44f, center.y - s * 0.25f, center.x - s * 0.42f, center.y + s * 0.50f)
                close()
            }
            drawPath(bishopBody, fill)
            drawPath(bishopBody, stroke, style = strokeStyle)
            // Top finial
            drawCircle(color = fill, radius = s * 0.13f, center = Offset(center.x, center.y - s * 0.80f))
            drawCircle(color = stroke, radius = s * 0.13f, center = Offset(center.x, center.y - s * 0.80f), style = strokeStyle)
            // Mitre slash
            drawLine(
                color = stroke,
                start = Offset(center.x - s * 0.16f, center.y - s * 0.28f),
                end = Offset(center.x + s * 0.18f, center.y + s * 0.06f),
                strokeWidth = s * 0.10f,
                cap = StrokeCap.Round
            )
        }

        PieceType.QUEEN -> {
            val queenPath = Path().apply {
                moveTo(center.x - s * 0.62f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.62f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.50f, center.y + s * 0.48f)
                lineTo(center.x + s * 0.72f, center.y - s * 0.44f)
                lineTo(center.x + s * 0.34f, center.y - s * 0.04f)
                lineTo(center.x + s * 0.36f, center.y - s * 0.68f)
                lineTo(center.x + s * 0.10f, center.y - s * 0.12f)
                lineTo(center.x, center.y - s * 0.76f)
                lineTo(center.x - s * 0.10f, center.y - s * 0.12f)
                lineTo(center.x - s * 0.36f, center.y - s * 0.68f)
                lineTo(center.x - s * 0.34f, center.y - s * 0.04f)
                lineTo(center.x - s * 0.72f, center.y - s * 0.44f)
                lineTo(center.x - s * 0.50f, center.y + s * 0.48f)
                close()
            }
            drawPath(queenPath, fill)
            drawPath(queenPath, stroke, style = strokeStyle)
            val tips = listOf(
                Offset(center.x - s * 0.72f, center.y - s * 0.48f),
                Offset(center.x - s * 0.36f, center.y - s * 0.72f),
                Offset(center.x, center.y - s * 0.80f),
                Offset(center.x + s * 0.36f, center.y - s * 0.72f),
                Offset(center.x + s * 0.72f, center.y - s * 0.48f)
            )
            tips.forEach { tip ->
                drawCircle(color = fill, radius = s * 0.09f, center = tip)
                drawCircle(color = stroke, radius = s * 0.09f, center = tip, style = strokeStyle)
            }
        }

        PieceType.KING -> {
            // Cross on top
            drawLine(
                color = stroke,
                start = Offset(center.x, center.y - s * 0.94f),
                end = Offset(center.x, center.y - s * 0.56f),
                strokeWidth = s * 0.13f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = stroke,
                start = Offset(center.x - s * 0.18f, center.y - s * 0.78f),
                end = Offset(center.x + s * 0.18f, center.y - s * 0.78f),
                strokeWidth = s * 0.13f,
                cap = StrokeCap.Round
            )
            val kingPath = Path().apply {
                moveTo(center.x - s * 0.62f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.62f, center.y + s * 0.78f)
                lineTo(center.x + s * 0.50f, center.y + s * 0.46f)
                cubicTo(
                    center.x + s * 0.82f, center.y - s * 0.18f,
                    center.x + s * 0.34f, center.y - s * 0.58f,
                    center.x, center.y - s * 0.44f
                )
                cubicTo(
                    center.x - s * 0.34f, center.y - s * 0.58f,
                    center.x - s * 0.82f, center.y - s * 0.18f,
                    center.x - s * 0.50f, center.y + s * 0.46f
                )
                close()
            }
            drawPath(kingPath, fill)
            drawPath(kingPath, stroke, style = strokeStyle)
            drawLine(accent, Offset(center.x - s * 0.44f, center.y + s * 0.48f), Offset(center.x + s * 0.44f, center.y + s * 0.48f), strokeWidth = s * 0.10f)
        }

        PieceType.NONE -> Unit
    }
}

/**
 * Draws a Chess.com-style circular classification badge with a crisp mark at the
 * top-right corner of the destination piece's square.
 */
private fun DrawScope.drawMoveClassificationCircle(
    square: Square,
    classification: MoveClassification,
    sqSize: Float,
    isFlipped: Boolean,
    measurer: TextMeasurer
) {
    if (square == Square.NONE) return
    val sqCenter = squareToCenterOffset(square, sqSize, isFlipped)
    val radius = (sqSize * 0.23f).coerceIn(8f, 26f)
    val boardLimit = sqSize * 8f

    val badgeCenter = Offset(
        x = (sqCenter.x + sqSize * 0.34f).coerceIn(radius + 2f, boardLimit - radius - 2f),
        y = (sqCenter.y - sqSize * 0.34f).coerceIn(radius + 2f, boardLimit - radius - 2f)
    )

    val badgeColor = classificationColor(classification)
    val inkColor = when (classification) {
        MoveClassification.INACCURACY,
        MoveClassification.GOOD,
        MoveClassification.EXCELLENT -> EvalBlack
        else -> EvalWhite
    }

    // Soft drop shadow for separation over any piece/square
    drawCircle(
        color = Color.Black.copy(alpha = 0.45f),
        radius = radius * 1.07f,
        center = Offset(badgeCenter.x + 1.5f, badgeCenter.y + 2f)
    )

    // Main classification circle
    drawCircle(
        color = badgeColor,
        radius = radius,
        center = badgeCenter
    )

    // Crisp outer rim
    drawCircle(
        color = EvalWhite.copy(alpha = 0.92f),
        radius = radius,
        center = badgeCenter,
        style = Stroke(width = (radius * 0.14f).coerceAtLeast(1.5f))
    )

    // Crisp centered symbol/vector mark
    val iconStroke = Stroke(
        width = (radius * 0.21f).coerceAtLeast(1.6f),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    when (classification) {
        MoveClassification.BEST -> {
            // Crisp 5-point star inside the circle
            val outerR = radius * 0.58f
            val innerR = radius * 0.26f
            val starPath = Path().apply {
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) outerR else innerR
                    val angle = (-PI / 2.0) + i * (PI / 5.0)
                    val px = badgeCenter.x + (r * cos(angle)).toFloat()
                    val py = badgeCenter.y + (r * sin(angle)).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(path = starPath, color = inkColor)
        }

        MoveClassification.EXCELLENT -> {
            // Crisp checkmark
            val checkPath = Path().apply {
                moveTo(badgeCenter.x - radius * 0.40f, badgeCenter.y + radius * 0.04f)
                lineTo(badgeCenter.x - radius * 0.10f, badgeCenter.y + radius * 0.34f)
                lineTo(badgeCenter.x + radius * 0.44f, badgeCenter.y - radius * 0.28f)
            }
            drawPath(path = checkPath, color = inkColor, style = iconStroke)
        }

        MoveClassification.GOOD -> {
            // Crisp inner ring matching Good's symbol
            drawCircle(
                color = inkColor,
                radius = radius * 0.36f,
                center = badgeCenter,
                style = iconStroke
            )
        }

        MoveClassification.BOOK -> {
            // Crisp open-book vector mark
            val bookW = radius * 0.46f
            val bookH = radius * 0.34f
            val bookStroke = Stroke(
                width = (radius * 0.15f).coerceAtLeast(1.3f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            val bookPath = Path().apply {
                // Left page
                moveTo(badgeCenter.x, badgeCenter.y - bookH * 0.55f)
                lineTo(badgeCenter.x - bookW, badgeCenter.y - bookH * 0.85f)
                lineTo(badgeCenter.x - bookW, badgeCenter.y + bookH * 0.65f)
                lineTo(badgeCenter.x, badgeCenter.y + bookH * 0.90f)
                // Right page
                lineTo(badgeCenter.x + bookW, badgeCenter.y + bookH * 0.65f)
                lineTo(badgeCenter.x + bookW, badgeCenter.y - bookH * 0.85f)
                close()
            }
            drawPath(path = bookPath, color = inkColor, style = bookStroke)
            drawLine(
                color = inkColor,
                start = Offset(badgeCenter.x, badgeCenter.y - bookH * 0.55f),
                end = Offset(badgeCenter.x, badgeCenter.y + bookH * 0.90f),
                strokeWidth = bookStroke.width,
                cap = StrokeCap.Round
            )
        }

        MoveClassification.MISSED_WIN -> {
            // Crisp diagonal cross inside the circle
            val arm = radius * 0.36f
            drawLine(
                color = inkColor,
                start = Offset(badgeCenter.x - arm, badgeCenter.y - arm),
                end = Offset(badgeCenter.x + arm, badgeCenter.y + arm),
                strokeWidth = iconStroke.width,
                cap = StrokeCap.Round
            )
            drawLine(
                color = inkColor,
                start = Offset(badgeCenter.x + arm, badgeCenter.y - arm),
                end = Offset(badgeCenter.x - arm, badgeCenter.y + arm),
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
            val fontSize = (if (mark.length > 1) radius * 0.94f else radius * 1.18f).toSp()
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
                    x = badgeCenter.x - layout.size.width / 2f,
                    y = badgeCenter.y - layout.size.height / 2f
                )
            )
        }
    }
}

