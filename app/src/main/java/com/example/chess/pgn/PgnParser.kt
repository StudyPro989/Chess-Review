package com.example.chess.pgn

import com.example.chess.model.ParsedMove
import com.example.chess.model.ParsedPgnGame
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveGenerator
import com.github.bhlangonijr.chesslib.pgn.PgnHolder
import java.io.File

const val STANDARD_START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

sealed interface PgnParseResult {
    data class Success(val games: List<ParsedPgnGame>) : PgnParseResult
    data class Failure(val errorMessage: String) : PgnParseResult
}

object PgnParser {

    /**
     * Parses single or multi-game PGN text using chesslib, validating headers and move legality.
     */
    fun parse(rawInput: String, cacheDir: File? = null): PgnParseResult {
        val sanitized = rawInput.trim()
        if (sanitized.isBlank()) {
            return PgnParseResult.Failure("The PGN content is empty.")
        }
        if (!looksLikePgn(sanitized)) {
            return PgnParseResult.Failure("Invalid PGN format. Expected chess headers or move notation (e.g., 1. e4 e5).")
        }

        val tempFile = try {
            if (cacheDir != null && cacheDir.exists()) {
                File.createTempFile("upload_", ".pgn", cacheDir)
            } else {
                kotlin.io.path.createTempFile("upload_", ".pgn").toFile()
            }
        } catch (e: Exception) {
            return PgnParseResult.Failure("Unable to prepare PGN buffer: ${e.message}")
        }

        return try {
            tempFile.writeText(normalizeLineEndings(sanitized))
            val holder = PgnHolder(tempFile.absolutePath)
            holder.loadPgn()

            val loadedGames = holder.games
            if (loadedGames.isNullOrEmpty()) {
                return PgnParseResult.Failure("No valid chess games were found in this PGN.")
            }

            val rawGameBlocks = splitRawPgnGames(sanitized)
            val parsedGames = mutableListOf<ParsedPgnGame>()

            loadedGames.forEachIndexed { idx, game ->
                try {
                    game.loadMoveText()
                } catch (_: Exception) {
                    // Continue with best-effort move extraction if minor trailing token fails
                }

                val initialFen = game.fen?.takeIf { it.isNotBlank() } ?: STANDARD_START_FEN
                val board = Board()
                try {
                    board.loadFromFen(initialFen)
                } catch (_: Exception) {
                    board.loadFromFen(STANDARD_START_FEN)
                }

                val halfMoves = game.halfMoves
                if (halfMoves == null || halfMoves.isEmpty()) {
                    return@forEachIndexed
                }

                val sanList = try {
                    halfMoves.toSanArray()
                } catch (_: Exception) {
                    emptyArray()
                }

                val commentsMap = game.comments ?: emptyMap()
                val variationsMap = game.variations ?: emptyMap()
                val parsedMoves = mutableListOf<ParsedMove>()

                for (plyIndex in 0 until halfMoves.size) {
                    val move = halfMoves[plyIndex]
                    val fenBefore = board.fen
                    val isWhite = board.sideToMove == Side.WHITE
                    val moveNum = board.moveCounter
                    val san = sanList.getOrNull(plyIndex)?.takeIf { it.isNotBlank() }
                        ?: moveToReadableSan(board, move)

                    val capturedBefore = board.getPiece(move.to) != Piece.NONE ||
                        (board.getPiece(move.from).pieceType == PieceType.PAWN &&
                            move.from.file != move.to.file &&
                            board.getPiece(move.to) == Piece.NONE)
                    val isCastle = board.getPiece(move.from).pieceType == PieceType.KING &&
                        kotlin.math.abs(move.from.file.ordinal - move.to.file.ordinal) == 2
                    val isPromotion = move.promotion != Piece.NONE

                    val legal = board.doMove(move, true)
                    if (!legal) {
                        return PgnParseResult.Failure(
                            "Illegal move '$san' found at move $moveNum in game ${idx + 1}."
                        )
                    }
                    val fenAfter = board.fen
                    val comment = commentsMap[plyIndex + 1] ?: commentsMap[plyIndex]
                    val variationStrings = variationsMap[plyIndex + 1]?.mapNotNull { varList ->
                        try {
                            varList.toSanArray().joinToString(" ").takeIf { it.isNotBlank() }
                        } catch (_: Exception) {
                            null
                        }
                    } ?: emptyList()

                    parsedMoves.add(
                        ParsedMove(
                            ply = plyIndex + 1,
                            moveNumber = moveNum,
                            isWhite = isWhite,
                            san = san,
                            uci = move.toString().lowercase(),
                            fenBefore = fenBefore,
                            fenAfter = fenAfter,
                            comment = comment?.trim()?.takeIf { it.isNotBlank() },
                            variations = variationStrings,
                            isCheck = board.isKingAttacked,
                            isCheckmate = board.isMated,
                            isCapture = capturedBefore,
                            isCastle = isCastle,
                            isPromotion = isPromotion
                        )
                    )
                }

                if (parsedMoves.isNotEmpty()) {
                    val whiteName = game.whitePlayer?.name?.takeIf { it.isNotBlank() } ?: "White"
                    val blackName = game.blackPlayer?.name?.takeIf { it.isNotBlank() } ?: "Black"
                    val event = game.round?.event?.name?.takeIf { it.isNotBlank() } ?: "Casual Game"
                    val site = game.round?.event?.site?.takeIf { it.isNotBlank() } ?: "?"
                    val date = game.date?.takeIf { it.isNotBlank() }
                        ?: game.round?.event?.startDate?.takeIf { it.isNotBlank() }
                        ?: "????.??.??"
                    val round = game.round?.number?.toString() ?: "?"
                    val result = game.result?.description?.takeIf { it.isNotBlank() } ?: "*"
                    val opening = game.opening?.takeIf { it.isNotBlank() }
                        ?: game.eco?.takeIf { it.isNotBlank() }
                        ?: inferOpeningName(parsedMoves)
                    val singleRawPgn = rawGameBlocks.getOrElse(idx) {
                        reconstructPgn(
                            white = whiteName,
                            black = blackName,
                            event = event,
                            date = date,
                            result = result,
                            moves = parsedMoves
                        )
                    }

                    parsedGames.add(
                        ParsedPgnGame(
                            indexInFile = idx,
                            whiteName = whiteName,
                            blackName = blackName,
                            event = event,
                            site = site,
                            date = date,
                            round = round,
                            result = result,
                            opening = opening,
                            initialFen = initialFen,
                            rawPgn = singleRawPgn,
                            moves = parsedMoves
                        )
                    )
                }
            }

            if (parsedGames.isEmpty()) {
                PgnParseResult.Failure("Parsed PGN contains no playable moves.")
            } else {
                PgnParseResult.Success(parsedGames)
            }
        } catch (e: Exception) {
            PgnParseResult.Failure("Failed to parse PGN: ${e.message ?: "Malformed PGN syntax"}")
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    /**
     * Converts a UCI move string (e.g. "e2e4", "e7e8q") on the given FEN to standard SAN.
     */
    fun uciToSan(fen: String, uci: String): String {
        if (uci.length < 4) return uci
        return try {
            val board = Board()
            board.loadFromFen(fen)
            val legalMoves = MoveGenerator.generateLegalMoves(board)
            val target = legalMoves.firstOrNull { it.toString().equals(uci, ignoreCase = true) }
                ?: return uci
            moveToReadableSan(board, target)
        } catch (_: Exception) {
            uci
        }
    }

    /**
     * Converts a list of UCI moves (a Stockfish PV) to readable SAN moves.
     */
    fun pvUciToSan(startFen: String, pvUci: List<String>, maxMoves: Int = 6): List<String> {
        val board = Board()
        try {
            board.loadFromFen(startFen)
        } catch (_: Exception) {
            return pvUci.take(maxMoves)
        }
        val result = mutableListOf<String>()
        for (uci in pvUci.take(maxMoves)) {
            val legalMoves = MoveGenerator.generateLegalMoves(board)
            val move = legalMoves.firstOrNull { it.toString().equals(uci, ignoreCase = true) } ?: break
            result.add(moveToReadableSan(board, move))
            board.doMove(move, true)
        }
        return result
    }

    fun moveToReadableSan(boardBefore: Board, move: Move): String {
        val piece = boardBefore.getPiece(move.from)
        if (piece == Piece.NONE) return move.toString()

        val pieceType = piece.pieceType
        val isCapture = boardBefore.getPiece(move.to) != Piece.NONE ||
            (pieceType == PieceType.PAWN && move.from.file != move.to.file)

        val base = if (pieceType == PieceType.KING &&
            kotlin.math.abs(move.from.file.ordinal - move.to.file.ordinal) == 2
        ) {
            if (move.to.file.ordinal > move.from.file.ordinal) "O-O" else "O-O-O"
        } else {
            val sb = StringBuilder()
            if (pieceType != PieceType.PAWN) {
                sb.append(pieceLetter(pieceType))
                val peers = MoveGenerator.generateLegalMoves(boardBefore).filter { other ->
                    other.to == move.to &&
                        other.from != move.from &&
                        boardBefore.getPiece(other.from) == piece
                }
                if (peers.isNotEmpty()) {
                    val sameFile = peers.any { it.from.file == move.from.file }
                    val sameRank = peers.any { it.from.rank == move.from.rank }
                    if (!sameFile) {
                        sb.append(move.from.file.notation.lowercase())
                    } else if (!sameRank) {
                        sb.append(move.from.rank.notation)
                    } else {
                        sb.append(move.from.value().lowercase())
                    }
                }
            } else if (isCapture) {
                sb.append(move.from.file.notation.lowercase())
            }
            if (isCapture) sb.append("x")
            sb.append(move.to.value().lowercase())
            if (move.promotion != Piece.NONE) {
                sb.append("=").append(pieceLetter(move.promotion.pieceType))
            }
            sb.toString()
        }

        val testBoard = boardBefore.clone()
        testBoard.doMove(move, false)
        val suffix = when {
            testBoard.isMated -> "#"
            testBoard.isKingAttacked -> "+"
            else -> ""
        }
        return base + suffix
    }

    private fun pieceLetter(type: PieceType): String = when (type) {
        PieceType.KING -> "K"
        PieceType.QUEEN -> "Q"
        PieceType.ROOK -> "R"
        PieceType.BISHOP -> "B"
        PieceType.KNIGHT -> "N"
        PieceType.PAWN, PieceType.NONE -> ""
    }

    private fun looksLikePgn(text: String): Boolean {
        val hasTag = Regex("""\[\s*[A-Za-z0-9_]+\s+"[^"]*"\s*]""").containsMatchIn(text)
        val hasMoves = Regex("""\b\d+\s*\.\s*(O-O(-O)?|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8])""").containsMatchIn(text)
        return hasTag || hasMoves
    }

    private fun normalizeLineEndings(text: String): String =
        text.replace("\r\n", "\n").replace("\r", "\n")

    private fun splitRawPgnGames(text: String): List<String> {
        val lines = normalizeLineEndings(text).lines()
        val blocks = mutableListOf<String>()
        val current = StringBuilder()
        var sawMovesInCurrent = false

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("[Event ") && sawMovesInCurrent) {
                blocks.add(current.toString().trim())
                current.clear()
                sawMovesInCurrent = false
            }
            if (trimmed.isNotEmpty() && !trimmed.startsWith("[")) {
                sawMovesInCurrent = true
            }
            current.appendLine(line)
        }
        if (current.isNotBlank()) {
            blocks.add(current.toString().trim())
        }
        return blocks
    }

    private fun reconstructPgn(
        white: String,
        black: String,
        event: String,
        date: String,
        result: String,
        moves: List<ParsedMove>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("""[Event "$event"]""")
        sb.appendLine("""[Date "$date"]""")
        sb.appendLine("""[White "$white"]""")
        sb.appendLine("""[Black "$black"]""")
        sb.appendLine("""[Result "$result"]""")
        sb.appendLine()
        moves.forEachIndexed { index, m ->
            if (m.isWhite) {
                sb.append("${m.moveNumber}. ${m.san} ")
            } else {
                if (index == 0) sb.append("${m.moveNumber}... ")
                sb.append("${m.san} ")
            }
        }
        sb.append(result)
        return sb.toString()
    }

    private fun inferOpeningName(moves: List<ParsedMove>): String {
        val line = moves.take(6).joinToString(" ") { it.san }
        return when {
            line.startsWith("e4 c5 Nf3 d6 d4 cxd4 Nxd4") -> "Sicilian Defense"
            line.startsWith("e4 c5") -> "Sicilian Defense"
            line.startsWith("e4 e5 Nf3 Nc6 Bb5") -> "Ruy Lopez"
            line.startsWith("e4 e5 Nf3 Nc6 Bc4") -> "Italian Game"
            line.startsWith("e4 e6") -> "French Defense"
            line.startsWith("e4 c6") -> "Caro-Kann Defense"
            line.startsWith("d4 d5 c4") -> "Queen's Gambit"
            line.startsWith("d4 Nf6 c4 g6") -> "King's Indian Defense"
            line.startsWith("d4 Nf6 c4 e6") -> "Nimzo / Queen's Indian Setup"
            line.startsWith("c4") -> "English Opening"
            line.startsWith("Nf3") -> "Réti Opening"
            line.startsWith("e4 e5") -> "King's Pawn Game"
            line.startsWith("d4 d5") -> "Queen's Pawn Game"
            else -> "Standard Opening"
        }
    }
}
