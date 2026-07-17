package chess.ai;

import chess.engine.Board;
import chess.engine.Color;
import chess.engine.Move;
import chess.engine.MoveCommand;

import java.util.List;

/**
 * AI opponent using the Minimax algorithm with Alpha-Beta pruning.
 * Traverses the game tree recursively (depth-first).
 * Incorporates Move Ordering (MVV-LVA) to maximize Alpha-Beta pruning efficiency.
 */
public class MinimaxPlayer {
    private final Color color;
    private final int maxDepth;

    public MinimaxPlayer(Color color, int maxDepth) {
        this.color = color;
        this.maxDepth = maxDepth;
    }

    public Move getBestMove(Board board) {
        List<Move> legalMoves = board.getLegalMoves();
        if (legalMoves.isEmpty()) return null;

        sortMoves(legalMoves);

        Move bestMove = null;
        int bestScore = color == Color.WHITE ? Integer.MIN_VALUE : Integer.MAX_VALUE;

        for (Move move : legalMoves) {
            MoveCommand cmd = new MoveCommand(board, move);
            board.executeCommand(cmd);

            int score = minimax(board, maxDepth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, color.opposite() == Color.WHITE);
            
            board.undoLastCommand();

            if (color == Color.WHITE) {
                if (score > bestScore) {
                    bestScore = score;
                    bestMove = move;
                }
            } else {
                if (score < bestScore) {
                    bestScore = score;
                    bestMove = move;
                }
            }
        }
        return bestMove == null ? legalMoves.get(0) : bestMove;
    }

    private int minimax(Board board, int depth, int alpha, int beta, boolean isMaximizingPlayer) {
        if (depth == 0 || board.isCheckmate() || board.isStalemate()) {
            return evaluateBoard(board);
        }

        List<Move> legalMoves = board.getLegalMoves();
        if (legalMoves.isEmpty()) return evaluateBoard(board);

        sortMoves(legalMoves);

        if (isMaximizingPlayer) {
            int maxEval = Integer.MIN_VALUE;
            for (Move move : legalMoves) {
                MoveCommand cmd = new MoveCommand(board, move);
                board.executeCommand(cmd);
                
                int eval = minimax(board, depth - 1, alpha, beta, false);
                
                board.undoLastCommand();
                
                maxEval = Math.max(maxEval, eval);
                alpha = Math.max(alpha, eval);
                if (beta <= alpha) break;
            }
            return maxEval;
        } else {
            int minEval = Integer.MAX_VALUE;
            for (Move move : legalMoves) {
                MoveCommand cmd = new MoveCommand(board, move);
                board.executeCommand(cmd);
                
                int eval = minimax(board, depth - 1, alpha, beta, true);
                
                board.undoLastCommand();
                
                minEval = Math.min(minEval, eval);
                beta = Math.min(beta, eval);
                if (beta <= alpha) break;
            }
            return minEval;
        }
    }

    /**
     * Sorts moves to optimize Alpha-Beta pruning cuts.
     * Evaluates captures and promotions first.
     */
    private void sortMoves(List<Move> moves) {
        moves.sort((m1, m2) -> {
            int score1 = getMoveScore(m1);
            int score2 = getMoveScore(m2);
            return Integer.compare(score2, score1); // Descending (highest score first)
        });
    }

    private int getMoveScore(Move m) {
        int score = 0;
        // 1. MVV-LVA (Most Valuable Victim - Least Valuable Aggressor)
        if (m.getCapturedPiece() != null) {
            score += 1000 * getPieceValue(m.getCapturedPiece().getType()) - getPieceValue(m.getMovingPiece().getType());
        }
        // 2. Promotion
        if (m.getPromotion() != null) {
            score += 900 * getPieceValue(m.getPromotion());
        }
        return score;
    }

    private int evaluateBoard(Board board) {
        if (board.isCheckmate()) {
            return board.getActiveColor() == Color.WHITE ? -10000 : 10000;
        }
        if (board.isStalemate()) {
            return 0; // Draw
        }

        int score = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                chess.engine.Piece p = board.getPiece(r, c);
                if (p != null) {
                    int val = getPieceValue(p.getType());
                    score += p.getColor() == Color.WHITE ? val : -val;
                }
            }
        }
        return score;
    }

    private int getPieceValue(chess.engine.PieceType type) {
        return switch (type) {
            case PAWN -> 10;
            case KNIGHT, BISHOP -> 30;
            case ROOK -> 50;
            case QUEEN -> 90;
            case KING -> 900;
        };
    }
}
