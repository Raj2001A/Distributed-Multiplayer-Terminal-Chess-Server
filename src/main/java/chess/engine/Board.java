package chess.engine;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * Represents the chess board and all game state.
 *
 * <p>Key data structures:
 * <ul>
 *   <li>{@code Piece[][] grid} – 8×8 array for O(1) piece lookup by position</li>
 *   <li>{@code LinkedList<Command> history} – move history supporting the Command pattern
 *       for undo/redo functionality</li>
 * </ul>
 *
 * <p>Key algorithms:
 * <ul>
 *   <li>Pseudo-legal move generation per piece type, then filtered through
 *       king-safety checks to produce fully legal moves</li>
 *   <li>Board state snapshot/restore via {@link BoardState} for efficient
 *       search tree traversal (used by the Minimax AI)</li>
 * </ul>
 */
public class Board {
    private Piece[][] grid;
    private Color activeColor;
    private boolean whiteKingCastle;
    private boolean whiteQueenCastle;
    private boolean blackKingCastle;
    private boolean blackQueenCastle;
    private Integer enPassantTargetCol;
    private int halfMoveClock;
    private int fullMoveNumber;

    private final LinkedList<Command> history = new LinkedList<>();
    private final LinkedList<Command> redoStack = new LinkedList<>();

    public Board() {
        initDefault();
    }

    /**
     * Sets up the standard chess starting position.
     */
    public void initDefault() {
        grid = new Piece[8][8];
        activeColor = Color.WHITE;
        whiteKingCastle = true;
        whiteQueenCastle = true;
        blackKingCastle = true;
        blackQueenCastle = true;
        enPassantTargetCol = null;
        halfMoveClock = 0;
        fullMoveNumber = 1;

        // Pawns
        for (int i = 0; i < 8; i++) {
            grid[1][i] = new Piece(Color.BLACK, PieceType.PAWN);
            grid[6][i] = new Piece(Color.WHITE, PieceType.PAWN);
        }

        // Back rank
        PieceType[] backRank = {
            PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
            PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK
        };
        for (int i = 0; i < 8; i++) {
            grid[0][i] = new Piece(Color.BLACK, backRank[i]);
            grid[7][i] = new Piece(Color.WHITE, backRank[i]);
        }
    }

    /**
     * Captures the full board state into an immutable snapshot.
     * Used by MoveCommand for undo support and by the AI for search tree traversal.
     */
    public BoardState getState() {
        return new BoardState(
            BoardState.copyGrid(grid),
            activeColor,
            whiteKingCastle, whiteQueenCastle,
            blackKingCastle, blackQueenCastle,
            enPassantTargetCol,
            halfMoveClock, fullMoveNumber
        );
    }

    /**
     * Restores the board to a previously captured state.
     */
    public void restoreState(BoardState state) {
        this.grid = BoardState.copyGrid(state.grid());
        this.activeColor = state.activeColor();
        this.whiteKingCastle = state.whiteKingCastle();
        this.whiteQueenCastle = state.whiteQueenCastle();
        this.blackKingCastle = state.blackKingCastle();
        this.blackQueenCastle = state.blackQueenCastle();
        this.enPassantTargetCol = state.enPassantTargetCol();
        this.halfMoveClock = state.halfMoveClock();
        this.fullMoveNumber = state.fullMoveNumber();
    }

    /**
     * Low-level move application. Updates the grid and switches the active color.
     * Does NOT record history – use {@link #executeCommand(Command)} for that.
     */
    public void applyMove(Move move) {
        Piece moving = move.getMovingPiece();
        grid[move.getToRow()][move.getToCol()] = moving;
        grid[move.getFromRow()][move.getFromCol()] = null;

        // Handle pawn promotion
        if (move.getPromotion() != null) {
            grid[move.getToRow()][move.getToCol()] = new Piece(moving.getColor(), move.getPromotion());
        }

        // Handle Castling Rook move
        if (move.isCastling()) {
            int r = move.getToRow();
            if (move.getToCol() == 6) { // King-side
                grid[r][5] = grid[r][7];
                grid[r][7] = null;
            } else if (move.getToCol() == 2) { // Queen-side
                grid[r][3] = grid[r][0];
                grid[r][0] = null;
            }
        }

        // Handle En Passant capture
        if (move.isEnPassant()) {
            grid[move.getFromRow()][move.getToCol()] = null;
        }

        // Update EP target col
        Integer nextEnPassantTargetCol = null;
        if (moving != null && moving.getType() == PieceType.PAWN) {
            if (Math.abs(move.getToRow() - move.getFromRow()) == 2) {
                nextEnPassantTargetCol = move.getFromCol();
            }
        }
        enPassantTargetCol = nextEnPassantTargetCol;

        // Update castling rights
        updateCastlingRights(move);

        activeColor = activeColor.opposite();
        if (activeColor == Color.WHITE) {
            fullMoveNumber++;
        }
    }

    private void updateCastlingRights(Move move) {
        Piece moving = move.getMovingPiece();
        if (moving.getType() == PieceType.KING) {
            if (moving.getColor() == Color.WHITE) {
                whiteKingCastle = false;
                whiteQueenCastle = false;
            } else {
                blackKingCastle = false;
                blackQueenCastle = false;
            }
        }
        if (moving.getType() == PieceType.ROOK) {
            if (move.getFromRow() == 7 && move.getFromCol() == 7) whiteKingCastle = false;
            if (move.getFromRow() == 7 && move.getFromCol() == 0) whiteQueenCastle = false;
            if (move.getFromRow() == 0 && move.getFromCol() == 7) blackKingCastle = false;
            if (move.getFromRow() == 0 && move.getFromCol() == 0) blackQueenCastle = false;
        }
    }

    /**
     * Executes a command and records it in history (Command pattern).
     * Clears the redo stack since a new move invalidates the redo chain.
     */
    public void executeCommand(Command cmd) {
        cmd.execute();
        history.add(cmd);
        redoStack.clear();
    }

    /**
     * Undoes the last command from history and pushes it onto the redo stack.
     */
    public void undoLastCommand() {
        if (!history.isEmpty()) {
            Command cmd = history.removeLast();
            cmd.undo();
            redoStack.push(cmd);
        }
    }

    /**
     * Redoes the most recently undone command.
     */
    public void redoLastCommand() {
        if (!redoStack.isEmpty()) {
            Command cmd = redoStack.pop();
            cmd.execute();
            history.add(cmd);
        }
    }

    public LinkedList<Command> getHistory() {
        return history;
    }

    public Piece getPiece(int row, int col) {
        if (row < 0 || row > 7 || col < 0 || col > 7) return null;
        return grid[row][col];
    }

    /**
     * Sets a piece at the given position. Used for testing setups.
     */
    public void setPiece(int row, int col, Piece piece) {
        if (row >= 0 && row <= 7 && col >= 0 && col <= 7) {
            grid[row][col] = piece;
        }
    }

    /**
     * Clears the entire board. Used for testing setups.
     */
    public void clearBoard() {
        grid = new Piece[8][8];
    }

    public void setActiveColor(Color color) {
        this.activeColor = color;
    }

    public Color getActiveColor() {
        return activeColor;
    }

    public Piece[][] getGrid() {
        return grid;
    }

    /**
     * Generates all strictly legal moves for the active color.
     * Works by generating pseudo-legal moves, then filtering out any
     * that would leave the king in check.
     */
    public List<Move> getLegalMoves() {
        List<Move> pseudoLegal = getPseudoLegalMoves(activeColor);
        List<Move> legal = new ArrayList<>();

        for (Move m : pseudoLegal) {
            BoardState state = getState();
            applyMove(m);
            // After applyMove, activeColor is flipped, so the side that just moved
            // is activeColor.opposite()
            if (!isKingInCheck(activeColor.opposite())) {
                legal.add(m);
            }
            restoreState(state);
        }
        return legal;
    }

    /**
     * Returns true if the given color's king is under attack.
     */
    public boolean isKingInCheck(Color color) {
        int kr = -1, kc = -1;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece p = grid[r][c];
                if (p != null && p.getColor() == color && p.getType() == PieceType.KING) {
                    kr = r;
                    kc = c;
                    break;
                }
            }
        }
        if (kr == -1) return false;
        return isSquareAttacked(kr, kc, color.opposite());
    }

    /**
     * Returns true if any opponent piece can attack the specified square.
     */
    public boolean isSquareAttacked(int row, int col, Color opponentColor) {
        // 1. Check pawns
        int pawnDir = opponentColor == Color.WHITE ? 1 : -1;
        for (int dc : new int[]{-1, 1}) {
            Piece p = getPiece(row + pawnDir, col + dc);
            if (p != null && p.getColor() == opponentColor && p.getType() == PieceType.PAWN) {
                return true;
            }
        }

        // 2. Check knights
        for (int[] j : KNIGHT_JUMPS) {
            Piece p = getPiece(row + j[0], col + j[1]);
            if (p != null && p.getColor() == opponentColor && p.getType() == PieceType.KNIGHT) {
                return true;
            }
        }

        // 3. Check sliding pieces (Bishops, Queens)
        for (int[] d : DIAGONAL_DIRS) {
            int nr = row, nc = col;
            while (true) {
                nr += d[0]; nc += d[1];
                if (nr < 0 || nr > 7 || nc < 0 || nc > 7) break;
                Piece p = grid[nr][nc];
                if (p != null) {
                    if (p.getColor() == opponentColor && (p.getType() == PieceType.BISHOP || p.getType() == PieceType.QUEEN)) {
                        return true;
                    }
                    break;
                }
            }
        }

        // 4. Check sliding pieces (Rooks, Queens)
        for (int[] d : ORTHOGONAL_DIRS) {
            int nr = row, nc = col;
            while (true) {
                nr += d[0]; nc += d[1];
                if (nr < 0 || nr > 7 || nc < 0 || nc > 7) break;
                Piece p = grid[nr][nc];
                if (p != null) {
                    if (p.getColor() == opponentColor && (p.getType() == PieceType.ROOK || p.getType() == PieceType.QUEEN)) {
                        return true;
                    }
                    break;
                }
            }
        }

        // 5. Check opponent king
        for (int[] d : ALL_DIRS) {
            Piece p = getPiece(row + d[0], col + d[1]);
            if (p != null && p.getColor() == opponentColor && p.getType() == PieceType.KING) {
                return true;
            }
        }

        return false;
    }

    /**
     * True if the active player is in checkmate (in check + no legal moves).
     */
    public boolean isCheckmate() {
        return isKingInCheck(activeColor) && getLegalMoves().isEmpty();
    }

    /**
     * True if the active player has no legal moves but is NOT in check (stalemate = draw).
     */
    public boolean isStalemate() {
        return !isKingInCheck(activeColor) && getLegalMoves().isEmpty();
    }

    // ---- Move generation ----

    private List<Move> getPseudoLegalMoves(Color color) {
        List<Move> moves = new ArrayList<>();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece p = grid[r][c];
                if (p != null && p.getColor() == color) {
                    moves.addAll(getPieceMoves(r, c, p));
                }
            }
        }
        return moves;
    }

    private List<Move> getPieceMoves(int r, int c, Piece p) {
        return switch (p.getType()) {
            case PAWN -> getPawnMoves(r, c, p);
            case KNIGHT -> getKnightMoves(r, c, p);
            case BISHOP -> getSlidingMoves(r, c, p, DIAGONAL_DIRS);
            case ROOK -> getSlidingMoves(r, c, p, ORTHOGONAL_DIRS);
            case QUEEN -> getSlidingMoves(r, c, p, ALL_DIRS);
            case KING -> getKingMoves(r, c, p);
        };
    }

    private List<Move> getPawnMoves(int r, int c, Piece p) {
        List<Move> moves = new ArrayList<>();
        int dir = p.getColor() == Color.WHITE ? -1 : 1;
        int promotionRow = p.getColor() == Color.WHITE ? 0 : 7;

        // Single push
        if (getPiece(r + dir, c) == null) {
            if (r + dir == promotionRow) {
                // Promotion to all four piece types
                for (PieceType promo : new PieceType[]{PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT}) {
                    moves.add(new Move(r, c, r + dir, c, p, null, promo, false, false));
                }
            } else {
                moves.add(new Move(r, c, r + dir, c, p, null));
            }

            // Double push from starting rank
            int startRow = p.getColor() == Color.WHITE ? 6 : 1;
            if (r == startRow && getPiece(r + 2 * dir, c) == null) {
                moves.add(new Move(r, c, r + 2 * dir, c, p, null));
            }
        }

        // Captures (diagonal)
        for (int dc : new int[]{-1, 1}) {
            Piece cap = getPiece(r + dir, c + dc);
            if (cap != null && cap.getColor() != p.getColor()) {
                if (r + dir == promotionRow) {
                    for (PieceType promo : new PieceType[]{PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT}) {
                        moves.add(new Move(r, c, r + dir, c + dc, p, cap, promo, false, false));
                    }
                } else {
                    moves.add(new Move(r, c, r + dir, c + dc, p, cap));
                }
            }
        }

        // En Passant captures
        if (enPassantTargetCol != null) {
            int epRow = p.getColor() == Color.WHITE ? 3 : 4;
            if (r == epRow) {
                for (int dc : new int[]{-1, 1}) {
                    if (c + dc == enPassantTargetCol) {
                        Piece cap = getPiece(r, c + dc);
                        if (cap != null && cap.getType() == PieceType.PAWN && cap.getColor() != p.getColor()) {
                            moves.add(new Move(r, c, r + dir, c + dc, p, cap, null, true, false));
                        }
                    }
                }
            }
        }

        return moves;
    }

    private static final int[][] KNIGHT_JUMPS = {
        {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
        {1, -2}, {1, 2}, {2, -1}, {2, 1}
    };

    private List<Move> getKnightMoves(int r, int c, Piece p) {
        List<Move> moves = new ArrayList<>();
        for (int[] j : KNIGHT_JUMPS) {
            int nr = r + j[0], nc = c + j[1];
            if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                Piece target = grid[nr][nc];
                if (target == null || target.getColor() != p.getColor()) {
                    moves.add(new Move(r, c, nr, nc, p, target));
                }
            }
        }
        return moves;
    }

    private static final int[][] DIAGONAL_DIRS = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
    private static final int[][] ORTHOGONAL_DIRS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    private static final int[][] ALL_DIRS = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}, {-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    private List<Move> getSlidingMoves(int r, int c, Piece p, int[][] dirs) {
        List<Move> moves = new ArrayList<>();
        for (int[] d : dirs) {
            int nr = r, nc = c;
            while (true) {
                nr += d[0];
                nc += d[1];
                if (nr < 0 || nr > 7 || nc < 0 || nc > 7) break;
                Piece target = grid[nr][nc];
                if (target == null) {
                    moves.add(new Move(r, c, nr, nc, p, null));
                } else {
                    if (target.getColor() != p.getColor()) {
                        moves.add(new Move(r, c, nr, nc, p, target));
                    }
                    break;
                }
            }
        }
        return moves;
    }

    private List<Move> getKingMoves(int r, int c, Piece p) {
        List<Move> moves = new ArrayList<>();
        for (int[] d : ALL_DIRS) {
            int nr = r + d[0], nc = c + d[1];
            if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                Piece target = grid[nr][nc];
                if (target == null || target.getColor() != p.getColor()) {
                    moves.add(new Move(r, c, nr, nc, p, target));
                }
            }
        }

        // Castling moves
        if (p.getColor() == Color.WHITE) {
            if (r == 7 && c == 4) {
                Color opp = Color.BLACK;
                if (whiteKingCastle && !isKingInCheck(Color.WHITE)) {
                    if (grid[7][5] == null && grid[7][6] == null) {
                        if (!isSquareAttacked(7, 5, opp) && !isSquareAttacked(7, 6, opp)) {
                            moves.add(new Move(7, 4, 7, 6, p, null, null, false, true));
                        }
                    }
                }
                if (whiteQueenCastle && !isKingInCheck(Color.WHITE)) {
                    if (grid[7][1] == null && grid[7][2] == null && grid[7][3] == null) {
                        if (!isSquareAttacked(7, 2, opp) && !isSquareAttacked(7, 3, opp)) {
                            moves.add(new Move(7, 4, 7, 2, p, null, null, false, true));
                        }
                    }
                }
            }
        } else {
            if (r == 0 && c == 4) {
                Color opp = Color.WHITE;
                if (blackKingCastle && !isKingInCheck(Color.BLACK)) {
                    if (grid[0][5] == null && grid[0][6] == null) {
                        if (!isSquareAttacked(0, 5, opp) && !isSquareAttacked(0, 6, opp)) {
                            moves.add(new Move(0, 4, 0, 6, p, null, null, false, true));
                        }
                    }
                }
                if (blackQueenCastle && !isKingInCheck(Color.BLACK)) {
                    if (grid[0][1] == null && grid[0][2] == null && grid[0][3] == null) {
                        if (!isSquareAttacked(0, 2, opp) && !isSquareAttacked(0, 3, opp)) {
                            moves.add(new Move(0, 4, 0, 2, p, null, null, false, true));
                        }
                    }
                }
            }
        }

        return moves;
    }
}
