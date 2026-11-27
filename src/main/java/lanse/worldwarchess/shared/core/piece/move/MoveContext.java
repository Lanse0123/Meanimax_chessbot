package lanse.worldwarchess.shared.core.piece.move;

import lanse.worldwarchess.shared.core.piece.Piece;
import lanse.worldwarchess.shared.core.piece.PieceType;
import lanse.worldwarchess.shared.core.worldmap.WorldMap;
import lanse.worldwarchess.shared.core.worldmap.board.Board;

import java.util.ArrayList;
import java.util.List;

/**
 * Written by Lanse
 * <br><br>
 * The rest of the game was not built for efficiency, but AI algorithms even with alpha beta pruning need to search
 * thousands or millions of positions, so this was made to make my life easier.
 **/
public final class MoveContext {
    private final Board board;
    private final List<Piece> pieces;
    private final Piece[][] occupancy;

    public Board board() {
        return board;
    }

    public List<Piece> pieces() {
        return pieces;
    }

    public Piece[][] occupancy() {
        return occupancy;
    }

    public MoveContext(Board board, List<Piece> pieces) {
        this.board = board;
        this.pieces = new ArrayList<>(pieces);
        this.occupancy = new Piece[board.getBoardSize()][board.getBoardSize()];

        for (Piece piece : this.pieces) {
            int x = piece.getPosX();
            int y = piece.getPosY();

            occupancy[x][y] = piece;
        }
    }

    public static MoveContext contextify(Board board) {
        return new MoveContext(board, new ArrayList<>(WorldMap.getMainPieces()));
    }

    public Piece getPieceAt(int x, int y, Piece ignoredPiece) {
        Piece piece = occupancy[x][y];
        return piece == ignoredPiece ? null : piece;
    }

    public void movePiece(Piece piece, int newX, int newY) {
        int oldX = piece.getPosX();
        int oldY = piece.getPosY();

        if (occupancy[oldX][oldY] == piece) {
            occupancy[oldX][oldY] = null;
        }

        piece.setBoardPosition(newX, newY);

        occupancy[newX][newY] = piece;
    }

    public void removePiece(Piece piece) {
        int x = piece.getPosX();
        int y = piece.getPosY();

        if (occupancy[x][y] == piece) {
            occupancy[x][y] = null;
        }

        pieces.remove(piece);
    }

    public void addPiece(Piece piece) {
        if (!pieces.contains(piece)) {
            pieces.add(piece);
        }

        int x = piece.getPosX();
        int y = piece.getPosY();

        occupancy[x][y] = piece;
    }

    public record TemporaryMove(Piece movingPiece, int oldX, int oldY, boolean oldHasMovedEver,
                                Piece capturedPiece, int capturedX, int capturedY, int capturedPieceIndex, Piece castlingRook,
                                int rookOldX, int rookOldY, boolean rookOldHasMovedEver) {}

    public TemporaryMove makeMove(Piece piece, int newX, int newY) {
        int oldX = piece.getPosX();
        int oldY = piece.getPosY();

        Piece captured = getPieceAt(newX, newY, piece);

        // En passant sucks
        if (captured == null && piece.getType() == PieceType.PAWN && oldX != newX && oldY != newY) {
            int enPassantRow = piece.getTeam() ? 4 : 3;

            if (oldY == enPassantRow) {
                Piece candidate = getPieceAt(newX, oldY, null);
                if (candidate != null && candidate.getType() == PieceType.PAWN && candidate.getTeam() != piece.getTeam() && MoveHistory.wasLastMovePawnDoubleAdvance(candidate.getPosX(), candidate.getPosY(), candidate.getTeam())) {
                    captured = candidate;
                }
            }
        }

        int capturedX = captured == null ? -1 : captured.getPosX();
        int capturedY = captured == null ? -1 : captured.getPosY();
        int capturedIndex = captured == null ? -1 : pieces.indexOf(captured);

        Piece rook = null;
        int rookOldX = -1;
        int rookOldY = -1;
        boolean rookOldHasMovedEver = false;

        // Castling made this so much more verbose
        if (piece.getType() == PieceType.KING && oldY == newY && Math.abs(newX - oldX) == 2) {
            rookOldX = newX > oldX ? board.getBoardSize() - 1 : 0;
            rookOldY = oldY;

            rook = getPieceAt(rookOldX, rookOldY, piece);

            if (rook != null && rook.getType() == PieceType.ROOK) {
                rookOldHasMovedEver = rook.hasMovedEver;
            } else {
                rook = null;
            }
        }

        TemporaryMove undo = new TemporaryMove(piece, oldX, oldY, piece.hasMovedEver, captured,
                capturedX, capturedY, capturedIndex, rook, rookOldX, rookOldY, rookOldHasMovedEver);

        if (captured != null) {
            removePiece(captured);
        }

        movePiece(piece, newX, newY);
        piece.hasMovedEver = true;

        if (rook != null) {
            int rookNewX = newX > oldX ? newX - 1 : newX + 1;
            movePiece(rook, rookNewX, oldY);
            rook.hasMovedEver = true;
        }

        return undo;
    }

    public void undoMove(TemporaryMove undo) {
        Piece piece = undo.movingPiece();

        Piece rook = undo.castlingRook();

        movePiece(piece, undo.oldX(), undo.oldY());
        piece.hasMovedEver = undo.oldHasMovedEver();

        if (rook != null) {
            movePiece(rook, undo.rookOldX(), undo.rookOldY());
            rook.hasMovedEver = undo.rookOldHasMovedEver();
        }

        Piece captured = undo.capturedPiece();
        if (captured != null) {
            pieces.add(undo.capturedPieceIndex(), captured);
            occupancy[undo.capturedX()][undo.capturedY()] = captured;
        }
    }

    public Piece findKing(boolean team) {
        for (Piece piece : pieces) {
            if (piece.getType() == PieceType.KING && piece.getTeam() == team) {
                return piece;
            }
        }

        return null;
    }


    public static MoveContext parseFEN(String fen, Board board) {
        String[] parts = fen.trim().split("\\s+");

        if (parts.length < 4) {
            throw new IllegalArgumentException("Invalid FEN: " + fen);
        }

        String position = parts[0];
        String activeColor = parts[1];
        String castling = parts[2];
        String enPassant = parts[3];

        List<Piece> pieces = new ArrayList<>();

        String[] ranks = position.split("/");

        if (ranks.length != 8) {
            throw new IllegalArgumentException("FEN must contain 8 ranks: " + fen);
        }

        for (int y = 0; y < 8; y++) {
            String rank = ranks[y];
            int x = 0;

            for (int i = 0; i < rank.length(); i++) {
                char symbol = rank.charAt(i);

                if (Character.isDigit(symbol)) {
                    x += Character.getNumericValue(symbol);
                    continue;
                }

                boolean isWhite = Character.isUpperCase(symbol);

                PieceType type = switch (Character.toLowerCase(symbol)) {
                    case 'p' -> PieceType.PAWN;
                    case 'n' -> PieceType.KNIGHT;
                    case 'b' -> PieceType.BISHOP;
                    case 'r' -> PieceType.ROOK;
                    case 'q' -> PieceType.QUEEN;
                    case 'k' -> PieceType.KING;
                    default -> throw new IllegalArgumentException("Invalid FEN piece: " + symbol);
                };

                if (x >= 8) {
                    throw new IllegalArgumentException("Invalid FEN rank: " + rank);
                }

                int playerID = isWhite ? 1 : 2;

                Piece piece = new Piece(playerID, type, isWhite, x, y);

                piece.hasMovedEver = switch (type) {
                    case KING -> isWhite ? !castling.contains("K") && !castling.contains("Q") : !castling.contains("k") && !castling.contains("q");

                    case ROOK -> isWhite ? !(y == 7 && x == 0 && castling.contains("Q")) && !(y == 7 && x == 7 && castling.contains("K"))
                            : !(y == 0 && x == 0 && castling.contains("q")) && !(y == 0 && x == 7 && castling.contains("k"));

                    case PAWN -> isWhite ? y != 6 : y != 1;

                    default -> true;
                };

                pieces.add(piece);
                x++;
            }

            if (x != 8) {
                throw new IllegalArgumentException("Invalid FEN rank width: " + rank);
            }
        }

        return new MoveContext(board, pieces);
    }

    //TODO - make this smarter, it is way too big rn
    // Instead of being 768 squares with a piece each, we should give it data about how many squares are being attacked,
    // How many legal moves there are, is king in check, etc
    public double[] encode() {
        double[] input = new double[64 * 12];

        for (Piece piece : pieces) {
            int x = piece.getPosX();
            int y = piece.getPosY();

            int square = y * 8 + x;

            int pieceIndex = switch (piece.getType()) {
                case PAWN -> 0;
                case KNIGHT -> 1;
                case BISHOP -> 2;
                case ROOK -> 3;
                case QUEEN -> 4;
                case KING -> 5;
            };

            if (!piece.getTeam()) {
                pieceIndex += 6;
            }

            input[square * 12 + pieceIndex] = 1.0;
        }

        return input;
    }
}