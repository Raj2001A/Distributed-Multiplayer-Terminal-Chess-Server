package chess.engine;

public class Move {
    private final int fromRow;
    private final int fromCol;
    private final int toRow;
    private final int toCol;
    private final Piece movingPiece;
    private final Piece capturedPiece;
    private final PieceType promotion;
    private final boolean isEnPassant;
    private final boolean isCastling;

    public Move(int fromRow, int fromCol, int toRow, int toCol, Piece movingPiece, Piece capturedPiece, PieceType promotion, boolean isEnPassant, boolean isCastling) {
        this.fromRow = fromRow;
        this.fromCol = fromCol;
        this.toRow = toRow;
        this.toCol = toCol;
        this.movingPiece = movingPiece;
        this.capturedPiece = capturedPiece;
        this.promotion = promotion;
        this.isEnPassant = isEnPassant;
        this.isCastling = isCastling;
    }

    public Move(int fromRow, int fromCol, int toRow, int toCol, Piece movingPiece, Piece capturedPiece) {
        this(fromRow, fromCol, toRow, toCol, movingPiece, capturedPiece, null, false, false);
    }

    public int getFromRow() { return fromRow; }
    public int getFromCol() { return fromCol; }
    public int getToRow() { return toRow; }
    public int getToCol() { return toCol; }
    public Piece getMovingPiece() { return movingPiece; }
    public Piece getCapturedPiece() { return capturedPiece; }
    public PieceType getPromotion() { return promotion; }
    public boolean isEnPassant() { return isEnPassant; }
    public boolean isCastling() { return isCastling; }

    public String toAlgebraic() {
        char fromF = (char) ('a' + fromCol);
        char fromR = (char) ('8' - fromRow);
        char toF = (char) ('a' + toCol);
        char toR = (char) ('8' - toRow);
        String p = promotion == null ? "" : promotion.name().substring(0, 1).toLowerCase();
        return "" + fromF + fromR + toF + toR + p;
    }

    @Override
    public String toString() {
        return toAlgebraic();
    }
}
