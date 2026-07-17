package chess.client;

import chess.engine.Board;
import chess.engine.Move;
import chess.engine.Piece;
import chess.server.grpc.*;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;

import java.util.Scanner;

/**
 * Terminal client using gRPC for bidirectional streaming of moves and game actions.
 */
public class GrpcTerminalClient {
    private final ManagedChannel channel;
    private final ChessServiceGrpc.ChessServiceStub asyncStub;
    private StreamObserver<GameAction> requestObserver;
    private final Board localBoard;
    private String sessionId;

    public GrpcTerminalClient(String host, int port) {
        this.channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .build();
        this.asyncStub = ChessServiceGrpc.newStub(channel);
        this.localBoard = new Board();
    }

    public void start() {
        requestObserver = asyncStub.streamGame(new StreamObserver<GameEvent>() {
            @Override
            public void onNext(GameEvent event) {
                switch (event.getEventCase()) {
                    case SESSION_CREATED -> {
                        sessionId = event.getSessionCreated().getSessionId();
                        System.out.println("Session created. ID: " + sessionId);
                        System.out.println("You are playing as WHITE. Waiting for opponent...");
                        renderBoard();
                    }
                    case JOINED -> {
                        System.out.println("Joined session as: " + event.getJoined().getColor());
                        renderBoard();
                    }
                    case MOVE_MADE -> {
                        String m = event.getMoveMade().getAlgebraicMove();
                        System.out.println("Move made: " + m);
                        applyMoveLocally(m);
                        renderBoard();
                    }
                    case GAME_OVER -> System.out.println("GAME OVER: " + event.getGameOver().getReason());
                    case ERROR -> System.out.println("ERROR: " + event.getError().getMessage());
                    case MESSAGE -> System.out.println("[INFO]: " + event.getMessage().getMessage());
                    case EVENT_NOT_SET -> {}
                }
            }

            @Override
            public void onError(Throwable t) {
                System.out.println("Connection error: " + t.getMessage());
            }

            @Override
            public void onCompleted() {
                System.out.println("Server connection closed.");
            }
        });

        Scanner scanner = new Scanner(System.in);
        System.out.println("Connected to Chess gRPC Server.");
        System.out.println("Commands: CREATE | JOIN <id> | SPECTATE <id> | MOVE <e2e4> | AI <depth> | QUIT");

        while (true) {
            String input = scanner.nextLine().trim();
            if (input.equalsIgnoreCase("QUIT")) {
                break;
            }
            handleInput(input);
        }

        requestObserver.onCompleted();
        channel.shutdown();
    }

    private void handleInput(String input) {
        if (input.isEmpty()) return;
        String[] parts = input.split("\\s+");
        String cmd = parts[0].toUpperCase();

        try {
            switch (cmd) {
                case "CREATE" -> requestObserver.onNext(GameAction.newBuilder()
                        .setCreate(CreateSessionRequest.newBuilder().build())
                        .build());
                case "JOIN" -> {
                    if (parts.length > 1) {
                        sessionId = parts[1];
                        requestObserver.onNext(GameAction.newBuilder()
                                .setSessionId(sessionId)
                                .setJoin(JoinSessionRequest.newBuilder().build())
                                .build());
                    } else {
                        System.out.println("Usage: JOIN <session-id>");
                    }
                }
                case "SPECTATE" -> {
                    if (parts.length > 1) {
                        sessionId = parts[1];
                        requestObserver.onNext(GameAction.newBuilder()
                                .setSessionId(sessionId)
                                .setSpectate(SpectateSessionRequest.newBuilder().build())
                                .build());
                    } else {
                        System.out.println("Usage: SPECTATE <session-id>");
                    }
                }
                case "MOVE" -> {
                    if (parts.length > 1) {
                        requestObserver.onNext(GameAction.newBuilder()
                                .setSessionId(sessionId)
                                .setMove(MoveRequest.newBuilder().setAlgebraicMove(parts[1]).build())
                                .build());
                    } else {
                        System.out.println("Usage: MOVE <e2e4>");
                    }
                }
                case "AI" -> {
                    int depth = 3;
                    if (parts.length > 1) {
                        try { depth = Integer.parseInt(parts[1]); } catch (NumberFormatException ignored) {}
                    }
                    requestObserver.onNext(GameAction.newBuilder()
                            .setSessionId(sessionId)
                            .setAi(AIRequest.newBuilder().setDepth(depth).build())
                            .build());
                }
                default -> System.out.println("Unknown command.");
            }
        } catch (Exception e) {
            System.out.println("Failed to send action: " + e.getMessage());
        }
    }

    private void applyMoveLocally(String m) {
        if (m.length() < 4) return;
        int fromCol = m.charAt(0) - 'a';
        int fromRow = '8' - m.charAt(1);
        int toCol = m.charAt(2) - 'a';
        int toRow = '8' - m.charAt(3);
        Piece movingPiece = localBoard.getPiece(fromRow, fromCol);
        Move move = new Move(fromRow, fromCol, toRow, toCol, movingPiece, null);
        localBoard.applyMove(move);
    }

    private void renderBoard() {
        System.out.println();
        for (int r = 0; r < 8; r++) {
            System.out.print((8 - r) + " ");
            for (int c = 0; c < 8; c++) {
                Piece p = localBoard.getPiece(r, c);
                if (p == null) {
                    System.out.print(". ");
                } else {
                    System.out.print(p.toChar() + " ");
                }
            }
            System.out.println();
        }
        System.out.println("  a b c d e f g h");
        System.out.println();
    }

    public static void main(String[] args) {
        new GrpcTerminalClient("localhost", 50051).start();
    }
}
