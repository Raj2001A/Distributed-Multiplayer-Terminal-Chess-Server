package chess.server.socket;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class ChessServer {
    private final int port;
    private final SessionManager sessionManager;

    public ChessServer(int port) {
        this.port = port;
        this.sessionManager = new SessionManager();
    }

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Chess Socket Server listening on port " + port);
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("New client connected: " + clientSocket.getInetAddress());
                ClientHandler handler = new ClientHandler(clientSocket, sessionManager);
                new Thread(handler).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        new ChessServer(8080).start();
    }
}
