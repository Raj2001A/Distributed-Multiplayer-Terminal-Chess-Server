package chess.server.grpc;

import chess.engine.Color;
import chess.engine.Move;
import chess.server.socket.ClientHandler;
import chess.server.socket.SessionManager;
import io.grpc.stub.StreamObserver;

/**
 * A lightweight adapter that extends {@link ClientHandler} to bridge
 * the Observer callbacks (onMoveMade, onGameOver, onMessage) into
 * the gRPC response stream.
 *
 * <p>This avoids creating a full socket-based ClientHandler for gRPC clients.
 * The {@code run()} method is a no-op since gRPC manages its own I/O.
 */
public class GrpcClientAdapter extends ClientHandler {
    private final StreamObserver<GameEvent> responseObserver;

    public GrpcClientAdapter(StreamObserver<GameEvent> responseObserver, SessionManager sessionManager) {
        super(null, sessionManager); // No socket needed for gRPC
        this.responseObserver = responseObserver;
    }

    @Override
    public void run() {
        // No-op: gRPC manages its own lifecycle
    }

    @Override
    public void onMoveMade(Move move) {
        responseObserver.onNext(GameEvent.newBuilder()
                .setMoveMade(MoveMadeEvent.newBuilder()
                        .setAlgebraicMove(move.toAlgebraic())
                        .build())
                .build());
    }

    @Override
    public void onGameOver(String reason) {
        responseObserver.onNext(GameEvent.newBuilder()
                .setGameOver(GameOverEvent.newBuilder()
                        .setReason(reason)
                        .build())
                .build());
    }

    @Override
    public void onMessage(String message) {
        responseObserver.onNext(GameEvent.newBuilder()
                .setMessage(MessageEvent.newBuilder()
                        .setMessage(message)
                        .build())
                .build());
    }
}
