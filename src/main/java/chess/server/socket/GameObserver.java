package chess.server.socket;

import chess.engine.Move;

public interface GameObserver {
    void onMoveMade(Move move);
    void onGameOver(String reason);
    void onMessage(String message);
}
