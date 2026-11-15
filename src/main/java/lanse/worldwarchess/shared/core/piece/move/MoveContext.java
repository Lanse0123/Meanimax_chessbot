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
}