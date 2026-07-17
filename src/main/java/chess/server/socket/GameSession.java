package chess.server.socket;

import chess.ai.MinimaxPlayer;
import chess.engine.Board;
import chess.engine.Color;
import chess.engine.Move;
import chess.engine.MoveCommand;
import chess.engine.PgnLogger;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a single game session between two players.
 * Uses the Observer pattern to notify spectators of events in real time.
 * Uses Command pattern for move execution (supports undo).
 * Uses HashMap (via SessionManager) for session lookups and LinkedList (via Board history) for move history.
 */
public class GameSession {
    private final String sessionId;
    private final Board board;
    private final List<GameObserver> spectators;

    private ClientHandler whitePlayer;
    private ClientHandler blackPlayer;

    public GameSession() {
        this.sessionId = UUID.randomUUID().toString().substring(0, 8);
        this.board = new Board();
        this.spectators = new ArrayList<>();
    }

    public String getSessionId() { return sessionId; }

    public Board getBoard() { return board; }

    public synchronized boolean join(ClientHandler client) {
        if (whitePlayer == null) {
            whitePlayer = client;
            client.setColor(Color.WHITE);
            return true;
        } else if (blackPlayer == null) {
            blackPlayer = client;
            client.setColor(Color.BLACK);
            return true;
        }
        return false;
    }

    public synchronized void addSpectator(GameObserver observer) {
        spectators.add(observer);
    }

    public synchronized void removeSpectator(GameObserver observer) {
        spectators.remove(observer);
    }

    /**
     * Validates and applies a move from the given player.
     * The move from the client only carries coordinates; we match it against
     * the full legal move list to get the enriched Move object (with piece info).
     */
    public synchronized boolean makeMove(ClientHandler player, Move move) {
        if (board.getActiveColor() != player.getColor()) {
            return false;
        }

        List<Move> legalMoves = board.getLegalMoves();
        Move matched = null;
        for (Move m : legalMoves) {
            if (m.getFromRow() == move.getFromRow() && m.getFromCol() == move.getFromCol() &&
                m.getToRow() == move.getToRow() && m.getToCol() == move.getToCol()) {
                matched = m;
                break;
            }
        }

        if (matched == null) return false;

        MoveCommand cmd = new MoveCommand(board, matched);
        board.executeCommand(cmd);

        notifyMove(matched);

        // Check end-game conditions
        if (board.isCheckmate()) {
            notifyGameOver("Checkmate! " + player.getColor() + " wins!");
            PgnLogger.logGame(board, 
                              player.getColor() == Color.WHITE ? "White Player" : "Opponent", 
                              player.getColor() == Color.BLACK ? "Black Player" : "Opponent", 
                              player.getColor() == Color.WHITE ? "1-0" : "0-1");
        } else if (board.isStalemate()) {
            notifyGameOver("Stalemate! The game is a draw.");
            PgnLogger.logGame(board, "White Player", "Black Player", "1/2-1/2");
        } else if (board.isKingInCheck(board.getActiveColor())) {
            notifyMessage(board.getActiveColor() + " is in check!");
        }

        return true;
    }

    /**
     * Asks the Minimax AI to play the current turn.
     */
    public synchronized void playAIMove(int depth) {
        MinimaxPlayer ai = new MinimaxPlayer(board.getActiveColor(), depth);
        Move bestMove = ai.getBestMove(board);
        if (bestMove != null) {
            MoveCommand cmd = new MoveCommand(board, bestMove);
            board.executeCommand(cmd);
            notifyMove(bestMove);

            if (board.isCheckmate()) {
                notifyGameOver("Checkmate! AI wins!");
                PgnLogger.logGame(board, 
                                  board.getActiveColor().opposite() == Color.WHITE ? "AI" : "Human",
                                  board.getActiveColor().opposite() == Color.BLACK ? "AI" : "Human",
                                  board.getActiveColor().opposite() == Color.WHITE ? "1-0" : "0-1");
            } else if (board.isStalemate()) {
                notifyGameOver("Stalemate! The game is a draw.");
                PgnLogger.logGame(board, "Human", "AI", "1/2-1/2");
            }
        } else {
            notifyMessage("AI has no legal moves.");
        }
    }

    private void notifyMove(Move move) {
        for (GameObserver obs : spectators) {
            obs.onMoveMade(move);
        }
        if (whitePlayer != null) whitePlayer.onMoveMade(move);
        if (blackPlayer != null) blackPlayer.onMoveMade(move);
    }

    private void notifyGameOver(String reason) {
        for (GameObserver obs : spectators) {
            obs.onGameOver(reason);
        }
        if (whitePlayer != null) whitePlayer.onGameOver(reason);
        if (blackPlayer != null) blackPlayer.onGameOver(reason);
    }

    private void notifyMessage(String message) {
        for (GameObserver obs : spectators) {
            obs.onMessage(message);
        }
        if (whitePlayer != null) whitePlayer.onMessage(message);
        if (blackPlayer != null) blackPlayer.onMessage(message);
    }
}
