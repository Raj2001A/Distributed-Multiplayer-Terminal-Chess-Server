package chess.engine;

public record BoardState(
    Piece[][] grid,
    Color activeColor,
    boolean whiteKingCastle,
    boolean whiteQueenCastle,
    boolean blackKingCastle,
    boolean blackQueenCastle,
    Integer enPassantTargetCol,
    int halfMoveClock,
    int fullMoveNumber
) {
    public static Piece[][] copyGrid(Piece[][] source) {
        Piece[][] dest = new Piece[8][8];
        for (int r = 0; r < 8; r++) {
            System.arraycopy(source[r], 0, dest[r], 0, 8);
        }
        return dest;
    }
}
