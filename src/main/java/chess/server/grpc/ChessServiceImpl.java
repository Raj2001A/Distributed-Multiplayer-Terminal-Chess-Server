package chess.server.grpc;

import chess.engine.Color;
import chess.engine.Move;
import chess.server.socket.GameObserver;
import chess.server.socket.GameSession;
import chess.server.socket.SessionManager;
import chess.server.socket.ClientHandler;
import io.grpc.stub.StreamObserver;

/**
 * gRPC service implementation using bidirectional streaming.
 * Each connected client opens a single StreamGame call.
 * Server-side events (moves, game-over) are pushed via the response stream.
 *
 * <p>Replaces the raw-socket networking layer while reusing the same
 * {@link SessionManager} and {@link GameSession} game logic.
 */
public class ChessServiceImpl extends ChessServiceGrpc.ChessServiceImplBase {
    private final SessionManager sessionManager;

    public ChessServiceImpl(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    @Override
    public StreamObserver<GameAction> streamGame(StreamObserver<GameEvent> responseObserver) {
        return new StreamObserver<>() {
            private GameSession currentSession;

            /**
             * A lightweight adapter that bridges GameSession's observer callbacks
             * to the gRPC response stream. This avoids creating a full ClientHandler
             * with a socket dependency just for the callback interface.
             */
            private final GrpcClientAdapter clientAdapter = new GrpcClientAdapter(responseObserver, sessionManager);

            @Override
            public void onNext(GameAction action) {
                switch (action.getActionCase()) {
                    case CREATE -> {
                        currentSession = sessionManager.createSession();
                        currentSession.join(clientAdapter);
                        responseObserver.onNext(GameEvent.newBuilder()
                                .setSessionCreated(SessionCreatedEvent.newBuilder()
                                        .setSessionId(currentSession.getSessionId())
                                        .build())
                                .build());
                    }
                    case JOIN -> {
                        currentSession = sessionManager.getSession(action.getSessionId());
                        if (currentSession != null && currentSession.join(clientAdapter)) {
                            responseObserver.onNext(GameEvent.newBuilder()
                                    .setJoined(JoinedEvent.newBuilder()
                                            .setColor(clientAdapter.getColor().name())
                                            .build())
                                    .build());
                        } else {
                            sendError("Failed to join session.");
                        }
                    }
                    case SPECTATE -> {
                        currentSession = sessionManager.getSession(action.getSessionId());
                        if (currentSession != null) {
                            currentSession.addSpectator(clientAdapter);
                            responseObserver.onNext(GameEvent.newBuilder()
                                    .setJoined(JoinedEvent.newBuilder()
                                            .setColor("SPECTATOR")
                                            .build())
                                    .build());
                        } else {
                            sendError("Session not found.");
                        }
                    }
                    case MOVE -> {
                        if (currentSession != null) {
                            String m = action.getMove().getAlgebraicMove();
                            Move parsed = parseMove(m);
                            if (parsed == null || !currentSession.makeMove(clientAdapter, parsed)) {
                                sendError("Invalid move.");
                            }
                        } else {
                            sendError("Not in a session.");
                        }
                    }
                    case AI -> {
                        if (currentSession != null) {
                            int depth = action.getAi().getDepth();
                            if (depth <= 0) depth = 3;
                            currentSession.playAIMove(depth);
                        } else {
                            sendError("Not in a session.");
                        }
                    }
                    case ACTION_NOT_SET -> sendError("No action specified.");
                }
            }

            @Override
            public void onError(Throwable t) {
                System.err.println("gRPC stream error: " + t.getMessage());
            }

            @Override
            public void onCompleted() {
                responseObserver.onCompleted();
            }

            private void sendError(String msg) {
                responseObserver.onNext(GameEvent.newBuilder()
                        .setError(ErrorEvent.newBuilder().setMessage(msg).build())
                        .build());
            }

            private Move parseMove(String m) {
                if (m == null || m.length() < 4) return null;
                int fromCol = m.charAt(0) - 'a';
                int fromRow = '8' - m.charAt(1);
                int toCol = m.charAt(2) - 'a';
                int toRow = '8' - m.charAt(3);
                if (fromRow < 0 || fromRow > 7 || fromCol < 0 || fromCol > 7 ||
                        toRow < 0 || toRow > 7 || toCol < 0 || toCol > 7) {
                    return null;
                }
                return new Move(fromRow, fromCol, toRow, toCol, null, null);
            }
        };
    }
}
