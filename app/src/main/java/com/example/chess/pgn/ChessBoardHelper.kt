package com.example.chess.pgn

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveGenerator

data class BoardUiState(
    val fen: String,
    val pieces: Map<Square, Piece>,
    val sideToMove: Side,
    val isKingInCheck: Boolean,
    val checkedKingSquare: Square?,
    val isCheckmate: Boolean,
    val isStalemate: Boolean,
    val isDraw: Boolean
)

object ChessBoardHelper {

    fun parseBoardState(fen: String): BoardUiState {
        val board = Board()
        runCatching { board.loadFromFen(fen) }

        val pieces = mutableMapOf<Square, Piece>()
        var whiteKingSq: Square? = null
        var blackKingSq: Square? = null

        for (sq in Square.entries) {
            if (sq == Square.NONE) continue
            val piece = board.getPiece(sq)
            if (piece != Piece.NONE) {
                pieces[sq] = piece
                if (piece == Piece.WHITE_KING) whiteKingSq = sq
                if (piece == Piece.BLACK_KING) blackKingSq = sq
            }
        }

        val inCheck = board.isKingAttacked
        val checkedKing = if (inCheck) {
            if (board.sideToMove == Side.WHITE) whiteKingSq else blackKingSq
        } else null

        return BoardUiState(
            fen = board.fen,
            pieces = pieces,
            sideToMove = board.sideToMove,
            isKingInCheck = inCheck,
            checkedKingSquare = checkedKing,
            isCheckmate = board.isMated,
            isStalemate = board.isStaleMate,
            isDraw = board.isDraw
        )
    }

    fun legalTargetsFrom(fen: String, fromSquare: Square): Set<Square> {
        return try {
            val board = Board().apply { loadFromFen(fen) }
            MoveGenerator.generateLegalMoves(board)
                .filter { it.from == fromSquare }
                .map { it.to }
                .toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun isPromotionMove(fen: String, fromSquare: Square, toSquare: Square): Boolean {
        return try {
            val board = Board().apply { loadFromFen(fen) }
            MoveGenerator.generateLegalMoves(board)
                .any { it.from == fromSquare && it.to == toSquare && it.promotion != Piece.NONE }
        } catch (_: Exception) {
            false
        }
    }

    data class AppliedMoveResult(
        val san: String,
        val uci: String,
        val fenAfter: String,
        val isCheck: Boolean,
        val isCheckmate: Boolean
    )

    fun tryMakeMove(
        fen: String,
        fromSquare: Square,
        toSquare: Square,
        promotionType: PieceType = PieceType.QUEEN
    ): AppliedMoveResult? {
        return try {
            val board = Board().apply { loadFromFen(fen) }
            val legalMoves = MoveGenerator.generateLegalMoves(board)
            val matching = legalMoves.filter { it.from == fromSquare && it.to == toSquare }
            if (matching.isEmpty()) return null

            val chosenMove: Move = if (matching.size == 1) {
                matching.first()
            } else {
                matching.firstOrNull { it.promotion.pieceType == promotionType }
                    ?: matching.first()
            }

            val san = PgnParser.moveToReadableSan(board, chosenMove)
            val success = board.doMove(chosenMove, true)
            if (!success) return null

            AppliedMoveResult(
                san = san,
                uci = chosenMove.toString().lowercase(),
                fenAfter = board.fen,
                isCheck = board.isKingAttacked,
                isCheckmate = board.isMated
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parseUciSquares(uci: String): Pair<Square, Square>? {
        if (uci.length < 4) return null
        return try {
            val from = Square.fromValue(uci.substring(0, 2).uppercase())
            val to = Square.fromValue(uci.substring(2, 4).uppercase())
            if (from == Square.NONE || to == Square.NONE) null else (from to to)
        } catch (_: Exception) {
            null
        }
    }

    data class MaterialAdvantage(
        val whiteAdvantage: Int = 0,
        val blackAdvantage: Int = 0
    )

    fun computeMaterialAdvantage(fen: String): MaterialAdvantage {
        return try {
            val board = Board().apply { loadFromFen(fen) }
            var whiteMat = 0
            var blackMat = 0
            for (sq in Square.entries) {
                if (sq == Square.NONE) continue
                val piece = board.getPiece(sq)
                if (piece == Piece.NONE) continue
                val pts = when (piece.pieceType) {
                    PieceType.PAWN -> 1
                    PieceType.KNIGHT, PieceType.BISHOP -> 3
                    PieceType.ROOK -> 5
                    PieceType.QUEEN -> 9
                    PieceType.KING, PieceType.NONE -> 0
                }
                if (piece.pieceSide == Side.WHITE) whiteMat += pts else blackMat += pts
            }
            val diff = whiteMat - blackMat
            MaterialAdvantage(
                whiteAdvantage = if (diff > 0) diff else 0,
                blackAdvantage = if (diff < 0) -diff else 0
            )
        } catch (_: Exception) {
            MaterialAdvantage()
        }
    }
}
