package lanse.worldwarchess.shared.core.screens.ingame;

import lanse.worldwarchess.shared.core.Timer;
import lanse.worldwarchess.shared.core.piece.PawnPromotionManager;
import lanse.worldwarchess.shared.core.piece.Piece;
import lanse.worldwarchess.shared.core.piece.marker.Marker;
import lanse.worldwarchess.shared.core.piece.move.LegalMoveDetector;
import lanse.worldwarchess.shared.core.piece.move.LegalMoveDrawer;
import lanse.worldwarchess.shared.core.piece.move.MoveContext;
import lanse.worldwarchess.shared.core.piece.move.MoveExecutor;
import lanse.worldwarchess.shared.core.screens.background.Background;
import lanse.worldwarchess.shared.core.sound.SoundManager;
import lanse.worldwarchess.shared.core.utils.Utils;
import lanse.worldwarchess.shared.core.worldmap.WorldMap;
import lanse.worldwarchess.shared.core.worldmap.board.Board;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.Optional;

public class GamePanel extends JPanel implements MouseWheelListener, MouseListener, MouseMotionListener, KeyListener {

    //This class is the main screen class responsible for calling all draw logic for the game,
    // and responsible for mouse listeners like zooming in and out, and moving left and right.
    public static String winningTeam;
    protected Piece selectedPiece = null;
    protected Board selectedBoard = null;
    protected List<LegalMoveDetector.Coordinate> legalMoves = List.of();
    protected boolean pieceDragging = false;
    protected final Point dragOffset = new Point(0, 0);
    protected Point currentDragPoint = new Point(0, 0);
    protected int originalLogicalX, originalLogicalY;
    public static SidebarEvaluator sidebarEvaluator;
    public SidebarMenu sidebarMenu;

    public GamePanel() {
        setLayout(new BorderLayout());

        WorldMap.initializeBoards();
        addMouseWheelListener(this);
        addMouseListener(this);
        addMouseMotionListener(this);
        addKeyListener(this);

        setFocusable(true);
        requestFocus();
        requestFocusInWindow();

        sidebarEvaluator = new SidebarEvaluator();
        add(sidebarEvaluator, BorderLayout.WEST);

        sidebarMenu = new SidebarMenu();
        add(sidebarMenu, BorderLayout.EAST);
    }

    public void recalculateLegalMoves() {
        if (selectedPiece != null) {
            legalMoves = LegalMoveDetector.getLegalMoves(selectedPiece, MoveContext.contextify(WorldMap.getBoard()));
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        int width = getWidth();
        int height = getHeight();
        int centerX = width / 2 + 2500;
        int centerY = height / 2;

        Background.draw(width, height, centerX, centerY, g2d);

        WorldMap.board.draw(g2d, 1.0);

        Marker.drawAllMarkers(1.0, g2d);

        // Highlight all legal moves
        LegalMoveDrawer.draw(pieceDragging, selectedPiece, legalMoves, g2d, 1.0);

        // Draw all pieces on top of the legal move indicators
        for (Piece piece : WorldMap.pieces) {
            if (piece != selectedPiece) {
                piece.draw(g2d, 1.0);
            }
        }

        // Draw the dragged piece on top
        if (selectedPiece != null) {
            selectedPiece.drawSelectedPiece(pieceDragging, selectedBoard, currentDragPoint, dragOffset, legalMoves, 1.0, g2d);
        }

        PawnPromotionManager.getInstance().drawPromotions(g2d, 1.0);

        Timer.draw(g, width, height, sidebarMenu);
    }

    // If left mouse button pressed, check if a piece is clicked.
    @Override
    public void mousePressed(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON1) {
            requestFocus();
            requestFocusInWindow();

            int worldX = e.getX();
            int worldY = e.getY();

            Board board = WorldMap.board;
            Rectangle region = getBoardRegion(board);
            if (region.contains(worldX, worldY)) {
                int baseTile = board.getBaseTileSize();
                int tileSize = (int) (baseTile * 1.0);

                int pieceLogicalX = (worldX - region.x) / tileSize;
                int pieceLogicalY = (worldY - region.y) / tileSize;

                // Get the nearest piece within snapping range of the click
                Optional<Piece> opt_piece = Utils.nearestPiece(new LegalMoveDetector.Coordinate(pieceLogicalX, pieceLogicalY), WorldMap.getMainPieces());
                opt_piece.ifPresent(piece -> selectPiece(piece, board, worldX, worldY));
            }
        }
    }

    // If dragging a piece, update its drag position
    @Override
    public void mouseDragged(MouseEvent e) {
        if (pieceDragging && selectedPiece != null) {
            currentDragPoint.x = e.getX();
            currentDragPoint.y = e.getY();
            repaint();
        }
    }

    // On mouse release, drop the piece or process promotion selection.
    @Override
    public void mouseReleased(MouseEvent e) {
        Point worldClick = new Point(e.getX(), e.getY());

        // promotion menu click
        if (PawnPromotionManager.getInstance().processClick(worldClick)) {
            SoundManager.promote();
            repaint();
            return;
        }

        if (!pieceDragging || selectedPiece == null || selectedBoard == null) return;

        LegalMoveDetector.Coordinate logicalCoords = Utils.pxToLogicalCoords(worldClick, 1.0);

        Board newBoard = WorldMap.getBoard();

        boolean sameSquare = logicalCoords.x() == originalLogicalX && logicalCoords.y() == originalLogicalY;

        boolean currentTeam = Timer.turnCounter % 2 == 0;

        boolean invalidMoveBase = newBoard == null || sameSquare || Timer.playerIDMovedList.contains(selectedPiece.getPlayerID()) || selectedPiece.getTeam() != currentTeam;

        if (invalidMoveBase) {
            resetDrag();
            legalMoves.clear();
            return;
        }

        // check if move is legal
        Optional<LegalMoveDetector.Coordinate> move = Utils.nearestLegalCoordinate(logicalCoords, legalMoves);
        legalMoves.clear();

        if (move.isPresent()) {
            LegalMoveDetector.Coordinate valid_move = move.get();
            // EXECUTE ORDER 66 or wait no I mean EXECUTE MOVE!!
            MoveExecutor.executeMove(selectedPiece, valid_move.x(), valid_move.y(), originalLogicalX, originalLogicalY, "move", true);
        }
        // handle illegal move
        else {
            selectedPiece.setBoardPosition(originalLogicalX, originalLogicalY);
            SoundManager.invalidMove();
        }

        resetDrag();
        repaint();
    }

    private void resetDrag() {
        pieceDragging = false;
        selectedPiece = null;
        selectedBoard = null;
    }

    // region in zoomed (world) coordinates.
    public static Rectangle getBoardRegion(Board board) {
        int baseTile = board.getBaseTileSize();
        int boardSize = board.getBoardSize();
        int x = (int)(board.getBoardX() * 1.0);
        int y = (int)(board.getBoardY() * 1.0);
        int width = (int)(boardSize * baseTile * 1.0);
        int height = (int)(boardSize * baseTile * 1.0);
        return new Rectangle(x, y, width, height);
    }

    private void selectPiece(Piece piece, Board board, int worldX, int worldY) {
        selectedPiece = piece;
        selectedBoard = board;
        recalculateLegalMoves();
        pieceDragging = true;
        originalLogicalX = piece.getPosX();
        originalLogicalY = piece.getPosY();

        currentDragPoint = new Point(worldX, worldY);
        dragOffset.x = worldX - (int)(piece.getPosX() * 1.0);
        dragOffset.y = worldY - (int)(piece.getPosY() * 1.0);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int key = e.getKeyCode();

        if (key == KeyEvent.VK_ESCAPE){
            sidebarMenu.toggleMenu();
        }

        repaint();
    }

    @Override public void mouseWheelMoved(MouseWheelEvent e) {}
    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseMoved(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}
    @Override public void keyReleased(KeyEvent keyEvent) {}
    @Override public void keyTyped(KeyEvent keyEvent) {}
}