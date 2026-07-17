package chess.server.grpc;

import chess.server.socket.SessionManager;
import io.grpc.Server;
import io.grpc.ServerBuilder;

import java.io.IOException;

public class ChessGrpcServer {
    private final int port;
    private final Server server;
    private final SessionManager sessionManager;

    public ChessGrpcServer(int port) {
        this.port = port;
        this.sessionManager = new SessionManager();
        this.server = ServerBuilder.forPort(port)
                .addService(new ChessServiceImpl(sessionManager))
                .build();
    }

    public void start() throws IOException {
        server.start();
        System.out.println("gRPC Server started, listening on " + port);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.err.println("*** shutting down gRPC server since JVM is shutting down");
            ChessGrpcServer.this.stop();
            System.err.println("*** server shut down");
        }));
    }

    public void stop() {
        if (server != null) {
            server.shutdown();
        }
    }

    public void blockUntilShutdown() throws InterruptedException {
        if (server != null) {
            server.awaitTermination();
        }
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        ChessGrpcServer server = new ChessGrpcServer(50051);
        server.start();
        server.blockUntilShutdown();
    }
}
